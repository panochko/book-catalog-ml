package ru.itmo.catalog.domain;

/**
 * Откуда пользователь пришёл к книге.
 */
public enum InteractionSource {

    /** Обычная навигация по каталогу. */
    CATALOG,

    /** Блок рекомендаций; такие события считаются конверсией в A/B-эксперименте. */
    RECOMMENDATION
}
