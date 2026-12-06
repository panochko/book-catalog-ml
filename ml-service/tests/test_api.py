from fastapi.testclient import TestClient
from langchain_core.language_models.fake_chat_models import FakeListChatModel

from app.main import create_app
from app.rag import NO_RESULT
from tests.conftest import settings


def genres(api, books, response) -> list[str]:
    return [books[hit["id"] - 1]["genre"] for hit in response.json()["hits"]]


def test_health(api, books):
    body = api.get("/health").json()
    assert body["status"] == "ok"
    assert body["indexed"] == len(books)
    assert body["llm_enabled"] is True


def test_search_finds_books_by_meaning_of_query(api, books):
    response = api.post("/search", json={"query": "детектив: расследование убийства", "limit": 5})
    assert response.status_code == 200
    assert "Детектив" in genres(api, books, response)[:3]


def test_search_validates_input(api):
    assert api.post("/search", json={"query": "", "limit": 5}).status_code == 422
    assert api.post("/search", json={"query": "java", "limit": 0}).status_code == 422


def test_similar_books(api, books):
    response = api.get("/books/1/similar", params={"limit": 3})
    assert response.status_code == 200
    ids = [hit["id"] for hit in response.json()["hits"]]
    assert 1 not in ids and len(ids) == 3
    assert genres(api, books, response).count("Программирование") >= 2


def test_similar_unknown_book_is_404(api):
    assert api.get("/books/9999/similar").status_code == 404


def test_recommend_follows_history(api, books):
    history = [{"book_id": 1, "event": "like"}, {"book_id": 2, "event": "purchase", "age_days": 3}]
    response = api.post("/recommend", json={"history": history, "limit": 3, "diversity": 0})
    hits = response.json()["hits"]
    assert len(hits) == 3 and not {1, 2} & {hit["id"] for hit in hits}
    assert [h["score"] for h in hits] == sorted((h["score"] for h in hits), reverse=True)
    assert genres(api, books, response).count("Программирование") >= 2


def test_recommend_diversity_changes_order_but_not_exclusions(api):
    history = [{"book_id": 1, "event": "like"}]
    plain = api.post("/recommend", json={"history": history, "limit": 5, "diversity": 0}).json()["hits"]
    diverse = api.post("/recommend", json={"history": history, "limit": 5, "diversity": 0.8}).json()["hits"]
    assert [h["id"] for h in plain] != [h["id"] for h in diverse]
    assert 1 not in {h["id"] for h in diverse}


def test_recommend_cold_start_is_empty(api):
    assert api.post("/recommend", json={"history": []}).json() == {"hits": []}


def test_recommend_validates_event_type(api):
    body = {"history": [{"book_id": 1, "event": "share"}]}
    assert api.post("/recommend", json=body).status_code == 422


def test_upsert_single_book_and_delete(api):
    book = {"title": "Космическая опера", "author": "Тест", "genre": "Фантастика", "description": "Корабли и звёзды."}
    assert api.put("/books/1000", json=book).status_code == 204
    assert api.get("/books/1000/similar").status_code == 200
    assert api.delete("/books/1000").status_code == 204
    assert api.get("/books/1000/similar").status_code == 404


def test_upsert_is_idempotent(api, books):
    book = {"id": 1, **books[0]}
    api.put("/books", json={"books": [book, book]})
    assert api.get("/health").json()["indexed"] == len(books)


def test_ask_uses_llm_and_returns_sources(api):
    body = api.post("/ask", json={"question": "Что почитать про многопоточность в Java?"}).json()
    assert body["answer"] == "Рекомендую [1]."
    assert body["llm_enabled"] is True
    assert len(body["sources"]) == 5 and {"id", "title", "author", "score"} <= set(body["sources"][0])


def test_ask_without_llm_returns_only_sources(books):
    with TestClient(create_app(settings())) as client:
        client.put("/books", json={"books": [{"id": 1, **books[0]}]})
        body = client.post("/ask", json={"question": "код"}).json()
    assert body["answer"] is None and body["llm_enabled"] is False and body["sources"]


def test_ask_skips_llm_when_nothing_is_relevant(books):
    app = create_app(settings(rag_min_score=0.99), llm=FakeListChatModel(responses=["не должно вызваться"]))
    with TestClient(app) as client:
        client.put("/books", json={"books": [{"id": 1, **books[0]}]})
        body = client.post("/ask", json={"question": "драконы и магия"}).json()
    assert body["answer"] == NO_RESULT and body["sources"] == []


def test_ask_maps_llm_failure_to_502(books):
    with TestClient(create_app(settings(), llm=FakeListChatModel(responses=[]))) as client:
        client.put("/books", json={"books": [{"id": 1, **books[0]}]})
        assert client.post("/ask", json={"question": "код"}).status_code == 502
