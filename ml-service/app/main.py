"""HTTP API of the ML service: book indexing, semantic search, recommendations and the RAG assistant."""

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
    """Objects created at startup and shared by all requests."""

    settings: Settings
    embedder: Embedder
    store: VectorStore
    rag: Any
    llm_enabled: bool


def build_llm(settings: Settings) -> BaseChatModel | None:
    """Client for an OpenAI-compatible API (OpenAI, vLLM, Ollama); None if no key is set."""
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
    """Book text for the embedding."""
    return ". ".join(part for part in (book.title, book.author, book.genre, book.description) if part)


def to_hits(hits: list[Hit]) -> HitsResponse:
    """Converts search results into an API response."""
    return HitsResponse(hits=[HitOut(id=hit.id, score=hit.score) for hit in hits])


def create_app(
    settings: Settings | None = None, embedder: Embedder | None = None, llm: BaseChatModel | None = None
) -> FastAPI:
    """Creates the application; embedder and llm can be replaced, for example in tests."""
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
        """Service status and number of indexed books."""
        return {
            "status": "ok",
            "embedder": type(svc.embedder).__name__,
            "indexed": svc.store.count(),
            "llm_enabled": svc.llm_enabled,
        }

    @app.put("/books")
    def upsert_books(payload: BulkBooks, svc: Svc) -> dict:
        """Indexes a batch of books."""
        if payload.books:
            index(svc, payload.books)
        return {"indexed": len(payload.books)}

    @app.put("/books/{book_id}", status_code=204)
    def upsert_book(book_id: int, book: BookDoc, svc: Svc) -> Response:
        """Indexes a single book."""
        index(svc, [BookIn(id=book_id, **book.model_dump())])
        return Response(status_code=204)

    @app.delete("/books/{book_id}", status_code=204)
    def delete_book(book_id: int, svc: Svc) -> Response:
        """Removes a book from the index."""
        svc.store.delete(book_id)
        return Response(status_code=204)

    @app.post("/search")
    def search(request: SearchRequest, svc: Svc) -> HitsResponse:
        """Semantic search by the meaning of the query."""
        return to_hits(svc.store.search(svc.embedder.embed_query(request.query), request.limit))

    @app.get("/books/{book_id}/similar")
    def similar(book_id: int, svc: Svc, limit: Annotated[int, Query(ge=1, le=50)] = 10) -> HitsResponse:
        """Books similar to the given one."""
        hits = svc.store.similar(book_id, limit)
        if hits is None:
            raise HTTPException(404, f"Book {book_id} is not indexed")
        return to_hits(hits)

    @app.post("/recommend")
    def recommend_books(request: RecommendRequest, svc: Svc) -> HitsResponse:
        """Personalized recommendations based on history; an empty list for a cold start."""
        hits = recommend(svc.store, request.history, request.limit, request.diversity, svc.settings.history_half_life_days)
        return to_hits(hits)

    @app.post("/ask")
    def ask(request: AskRequest, svc: Svc) -> AskResponse:
        """The assistant's answer to a question about the catalog, listing the books used."""
        try:
            state = svc.rag.invoke({"question": request.question, "sources": [], "answer": None})
        except Exception as error:
            log.exception("RAG assistant error")
            raise HTTPException(502, "Failed to get an answer from the assistant") from error
        sources = [
            Source(id=hit.id, score=hit.score, title=hit.payload["title"], author=hit.payload["author"])
            for hit in state["sources"]
        ]
        return AskResponse(answer=state["answer"], llm_enabled=svc.llm_enabled, sources=sources)

    return app


app = create_app()
