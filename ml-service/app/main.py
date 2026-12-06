"""HTTP-API ML-сервиса: индексация книг, семантический поиск, рекомендации и RAG-ассистент."""

import logging
from contextlib import asynccontextmanager
from dataclasses import dataclass
from typing import Annotated, Any

from fastapi import Depends, FastAPI, HTTPException, Query, Request, Response
from langchain_core.language_models import BaseChatModel
from qdrant_client import QdrantClient

from app.config import Settings, get_settings
from app.embedder import Embedder, build_embedder
from app.rag import build_rag
from app.recsys import recommend
from app.schemas import (
    AskRequest,
    AskResponse,
    BookDoc,
    BookIn,
    BulkBooks,
    HitOut,
    HitsResponse,
    RecommendRequest,
    SearchRequest,
    Source,
)
from app.store import Hit, VectorStore, wait_until_ready

log = logging.getLogger(__name__)


@dataclass
class Services:
    """Объекты, создаваемые при старте и общие для всех запросов."""

    settings: Settings
    embedder: Embedder
    store: VectorStore
    rag: Any
    llm_enabled: bool


def build_llm(settings: Settings) -> BaseChatModel | None:
    """Клиент OpenAI-совместимого API (OpenAI, vLLM, Ollama); None, если ключ не задан."""
    if not settings.openai_api_key:
        return None
    from langchain_openai import ChatOpenAI

    return ChatOpenAI(
        model=settings.llm_model,
        api_key=settings.openai_api_key,
        base_url=settings.openai_base_url or None,
        temperature=0.2,
        timeout=60,
        max_retries=1,
    )


def document_text(book: BookDoc) -> str:
    """Текст книги для эмбеддинга."""
    return ". ".join(part for part in (book.title, book.author, book.genre, book.description) if part)


def to_hits(hits: list[Hit]) -> HitsResponse:
    """Преобразует результаты поиска в ответ API."""
    return HitsResponse(hits=[HitOut(id=hit.id, score=hit.score) for hit in hits])


def create_app(
    settings: Settings | None = None, embedder: Embedder | None = None, llm: BaseChatModel | None = None
) -> FastAPI:
    """Создаёт приложение; embedder и llm можно подменить, например в тестах."""
    settings = settings or get_settings()

    @asynccontextmanager
    async def lifespan(app: FastAPI):
        model = embedder or build_embedder(settings)
        if settings.qdrant_url:
            client = QdrantClient(url=settings.qdrant_url, check_compatibility=False)
            wait_until_ready(client)
        else:
            client = QdrantClient(":memory:")
        store = VectorStore(client, settings.qdrant_collection, model.dim)
        chat = llm or build_llm(settings)
        rag = build_rag(store, model, chat, settings.rag_top_k, settings.rag_min_score)
        app.state.services = Services(settings, model, store, rag, chat is not None)
        yield
        client.close()

    app = FastAPI(title="Book Catalog ML Service", lifespan=lifespan)

    def get_services(request: Request) -> Services:
        return request.app.state.services

    Svc = Annotated[Services, Depends(get_services)]

    def index(svc: Services, books: list[BookIn]) -> None:
        vectors = svc.embedder.embed_passages([document_text(book) for book in books])
        payloads = [book.model_dump(exclude={"id"}) for book in books]
        svc.store.upsert([book.id for book in books], vectors, payloads)

    @app.get("/health")
    def health(svc: Svc) -> dict:
        """Состояние сервиса и число проиндексированных книг."""
        return {
            "status": "ok",
            "embedder": type(svc.embedder).__name__,
            "indexed": svc.store.count(),
            "llm_enabled": svc.llm_enabled,
        }

    @app.put("/books")
    def upsert_books(payload: BulkBooks, svc: Svc) -> dict:
        """Индексирует пакет книг."""
        if payload.books:
            index(svc, payload.books)
        return {"indexed": len(payload.books)}

    @app.put("/books/{book_id}", status_code=204)
    def upsert_book(book_id: int, book: BookDoc, svc: Svc) -> Response:
        """Индексирует одну книгу."""
        index(svc, [BookIn(id=book_id, **book.model_dump())])
        return Response(status_code=204)

    @app.delete("/books/{book_id}", status_code=204)
    def delete_book(book_id: int, svc: Svc) -> Response:
        """Удаляет книгу из индекса."""
        svc.store.delete(book_id)
        return Response(status_code=204)

    @app.post("/search")
    def search(request: SearchRequest, svc: Svc) -> HitsResponse:
        """Семантический поиск по смыслу запроса."""
        return to_hits(svc.store.search(svc.embedder.embed_query(request.query), request.limit))

    @app.get("/books/{book_id}/similar")
    def similar(book_id: int, svc: Svc, limit: Annotated[int, Query(ge=1, le=50)] = 10) -> HitsResponse:
        """Книги, похожие на заданную."""
        hits = svc.store.similar(book_id, limit)
        if hits is None:
            raise HTTPException(404, f"Книга {book_id} не проиндексирована")
        return to_hits(hits)

    @app.post("/recommend")
    def recommend_books(request: RecommendRequest, svc: Svc) -> HitsResponse:
        """Персональные рекомендации по истории; пустой список для холодного старта."""
        hits = recommend(svc.store, request.history, request.limit, request.diversity, svc.settings.history_half_life_days)
        return to_hits(hits)

    @app.post("/ask")
    def ask(request: AskRequest, svc: Svc) -> AskResponse:
        """Ответ ассистента на вопрос о каталоге с указанием использованных книг."""
        try:
            state = svc.rag.invoke({"question": request.question, "sources": [], "answer": None})
        except Exception as error:
            log.exception("Ошибка RAG-ассистента")
            raise HTTPException(502, "Не удалось получить ответ ассистента") from error
        sources = [
            Source(id=hit.id, score=hit.score, title=hit.payload["title"], author=hit.payload["author"])
            for hit in state["sources"]
        ]
        return AskResponse(answer=state["answer"], llm_enabled=svc.llm_enabled, sources=sources)

    return app


app = create_app()
