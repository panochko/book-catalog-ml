import pytest
from fastapi.testclient import TestClient
from langchain_core.language_models.fake_chat_models import FakeListChatModel
from qdrant_client import QdrantClient

from app.config import Settings
from app.embedder import HashEmbedder
from app.main import create_app
from app.store import VectorStore
from tools.synthetic import load_books


def settings(**overrides) -> Settings:
    return Settings(embedder="hash", openai_api_key=None, **overrides)


@pytest.fixture(scope="session")
def books() -> list[dict]:
    return load_books()


@pytest.fixture(scope="session")
def embedder() -> HashEmbedder:
    return HashEmbedder()


@pytest.fixture
def store(books, embedder) -> VectorStore:
    """Хранилище в памяти с проиндексированным каталогом; id книги равен её позиции плюс один."""
    store = VectorStore(QdrantClient(":memory:"), "test", embedder.dim)
    texts = [". ".join(filter(None, (b["title"], b["author"], b["genre"], b["description"]))) for b in books]
    store.upsert(
        list(range(1, len(books) + 1)),
        embedder.embed_passages(texts),
        [{"title": b["title"], "author": b["author"], "genre": b["genre"]} for b in books],
    )
    return store


def make_client(app) -> TestClient:
    return TestClient(app)


@pytest.fixture
def api(books):
    """API с фейковой LLM, каталог проиндексирован через HTTP."""
    app = create_app(settings(), llm=FakeListChatModel(responses=["Рекомендую [1]."]))
    with TestClient(app) as client:
        payload = {"books": [{"id": i + 1, **book} for i, book in enumerate(books)]}
        assert client.put("/books", json=payload).json() == {"indexed": len(books)}
        yield client
