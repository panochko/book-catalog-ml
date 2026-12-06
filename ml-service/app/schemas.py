"""Схемы запросов и ответов HTTP-API."""

from typing import Literal

from pydantic import BaseModel, Field


class BookDoc(BaseModel):
    """Текстовые поля книги, по которым строится эмбеддинг."""

    title: str = Field(min_length=1)
    author: str = Field(min_length=1)
    genre: str | None = None
    description: str | None = Field(default=None, max_length=5000)
    year: int | None = None


class BookIn(BookDoc):
    """Книга с идентификатором из основной базы."""

    id: int


class BulkBooks(BaseModel):
    """Пакет книг для индексации."""

    books: list[BookIn] = Field(max_length=1000)


class SearchRequest(BaseModel):
    """Семантический поиск по тексту запроса."""

    query: str = Field(min_length=1, max_length=500)
    limit: int = Field(default=10, ge=1, le=50)


class HistoryItem(BaseModel):
    """Событие пользователя над книгой."""

    book_id: int
    event: Literal["view", "like", "purchase"]
    age_days: float = Field(default=0.0, ge=0)


class RecommendRequest(BaseModel):
    """Запрос персональных рекомендаций по истории событий."""

    history: list[HistoryItem] = Field(max_length=500)
    limit: int = Field(default=10, ge=1, le=50)
    diversity: float = Field(default=0.3, ge=0, le=1)


class AskRequest(BaseModel):
    """Вопрос ассистенту."""

    question: str = Field(min_length=1, max_length=500)


class HitOut(BaseModel):
    """Книга и её оценка релевантности (косинусное сходство)."""

    id: int
    score: float


class HitsResponse(BaseModel):
    """Список найденных книг по убыванию релевантности."""

    hits: list[HitOut]


class Source(HitOut):
    """Книга, использованная как контекст ответа."""

    title: str
    author: str


class AskResponse(BaseModel):
    """Ответ ассистента; answer равен None, если LLM не настроена."""

    answer: str | None
    llm_enabled: bool
    sources: list[Source]
