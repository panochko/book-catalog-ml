import numpy as np

from app.embedder import HashEmbedder


def test_vectors_are_deterministic_and_normalized():
    embedder = HashEmbedder()
    first = embedder.embed_query("многопоточность в Java")
    assert np.allclose(first, embedder.embed_query("многопоточность в Java"))
    assert np.isclose(np.linalg.norm(first), 1.0)
    assert first.shape == (embedder.dim,)


def test_related_texts_are_closer_than_unrelated():
    embedder = HashEmbedder()
    query, related, unrelated = embedder.embed_passages(
        ["потоки и многопоточность в Java", "параллельное программирование: многопоточный код на Java", "драконы и магия"]
    )
    assert query @ related > query @ unrelated + 0.2


def test_word_forms_share_features():
    embedder = HashEmbedder()
    book, books = embedder.embed_passages(["книга", "книги"])
    assert book @ books > 0.3


def test_empty_batch_and_empty_text():
    embedder = HashEmbedder()
    assert embedder.embed_passages([]).shape == (0, embedder.dim)
    assert not embedder.embed_query("").any()
