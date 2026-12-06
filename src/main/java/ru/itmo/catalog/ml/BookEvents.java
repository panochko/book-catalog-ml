package ru.itmo.catalog.ml;

/**
 * События изменения каталога, по которым обновляется векторный индекс после фиксации транзакции.
 */
public interface BookEvents {

    /**
     * Книга создана или изменена.
     *
     * @param doc снимок полей книги для индексации
     */
    record Upserted(MlClient.Doc doc) {
    }

    /**
     * Книга удалена.
     *
     * @param id идентификатор книги
     */
    record Deleted(long id) {
    }
}
