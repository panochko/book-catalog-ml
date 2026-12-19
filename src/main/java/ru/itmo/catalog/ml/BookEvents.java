package ru.itmo.catalog.ml;

/**
 * Catalog change events that update the vector index after the transaction commits.
 */
public interface BookEvents {

    /**
     * A book was created or changed.
     *
     * @param doc snapshot of the book fields for indexing
     */
    record Upserted(MlClient.Doc doc) {
    }

    /**
     * A book was deleted.
     *
     * @param id book identifier
     */
    record Deleted(long id) {
    }
}
