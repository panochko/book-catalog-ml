"""HTTP API request and response schemas."""

from typing import Literal

from pydantic import BaseModel, Field


class BookDoc(BaseModel):
    """Text fields of a book from which the embedding is built."""

    title: str = Field(min_length=1)
    author: str = Field(min_length=1)
    genre: str | None = None
    description: str | None = Field(default=None, max_length=5000)
    year: int | None = None


class BookIn(BookDoc):
    """A book with its identifier from the main database."""

    id: int


class BulkBooks(BaseModel):
    """A batch of books to index."""

    books: list[BookIn] = Field(max_length=1000)


class SearchRequest(BaseModel):
    """Semantic search by query text."""

    query: str = Field(min_length=1, max_length=500)
    limit: int = Field(default=10, ge=1, le=50)


class HistoryItem(BaseModel):
    """A user event on a book."""

    book_id: int
    event: Literal["view", "like", "purchase"]
    age_days: float = Field(default=0.0, ge=0)


class RecommendRequest(BaseModel):
    """Request for personalized recommendations based on the event history."""

    history: list[HistoryItem] = Field(max_length=500)
    limit: int = Field(default=10, ge=1, le=50)
    diversity: float = Field(default=0.3, ge=0, le=1)


class AskRequest(BaseModel):
    """A question to the assistant."""

    question: str = Field(min_length=1, max_length=500)


class HitOut(BaseModel):
    """A book and its relevance score (cosine similarity)."""

    id: int
    score: float


class HitsResponse(BaseModel):
    """List of found books in descending order of relevance."""

    hits: list[HitOut]


class Source(HitOut):
    """A book used as context for the answer."""

    title: str
    author: str


class AskResponse(BaseModel):
    """The assistant's answer; answer is None if no LLM is configured."""

    answer: str | None
    llm_enabled: bool
    sources: list[Source]
