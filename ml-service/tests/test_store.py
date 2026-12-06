def genre(store, book_id) -> str:
    return store.search(store.vectors([book_id])[book_id], 1)[0].payload["genre"]


def test_search_returns_nearest_first(store, embedder):
    hits = store.search(embedder.embed_query("детектив: расследование убийства"), 5)
    assert len(hits) == 5
    assert [h.score for h in hits] == sorted((h.score for h in hits), reverse=True)
    assert "Детектив" in {h.payload["genre"] for h in hits[:3]}


def test_exclude_skips_listed_ids(store, embedder):
    query = embedder.embed_query("детектив")
    top = store.search(query, 3)
    rest = store.search(query, 3, exclude=[h.id for h in top])
    assert not {h.id for h in top} & {h.id for h in rest}


def test_similar_excludes_the_book_itself(store):
    hits = store.similar(1, 5)
    assert 1 not in {h.id for h in hits}
    assert len(hits) == 5


def test_similar_unknown_book_returns_none(store):
    assert store.similar(9999, 5) is None


def test_vectors_skip_unknown_ids(store):
    assert set(store.vectors([1, 9999])) == {1}
    assert store.vectors([]) == {}


def test_delete_removes_book(store):
    before = store.count()
    store.delete(1)
    store.delete(9999)
    assert store.count() == before - 1
    assert 1 not in store.vectors([1])


def test_search_with_vectors(store, embedder):
    hits = store.search(embedder.embed_query("фэнтези"), 2, with_vectors=True)
    assert all(h.vector is not None and h.vector.shape == (embedder.dim,) for h in hits)
