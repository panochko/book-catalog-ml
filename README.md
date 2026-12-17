<div align="center">

# 📚 Book Catalog + ML

**REST-сервис каталога книг с семантическим поиском, рекомендациями, RAG-ассистентом и A/B-тестом**

![Java](https://img.shields.io/badge/Java-21+-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.5-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-4169E1?logo=postgresql&logoColor=white)
![Python](https://img.shields.io/badge/Python-3.12-3776AB?logo=python&logoColor=white)
![FastAPI](https://img.shields.io/badge/FastAPI-ML--service-009688?logo=fastapi&logoColor=white)
![Qdrant](https://img.shields.io/badge/Qdrant-vector_DB-DC244C)
![LangGraph](https://img.shields.io/badge/LangGraph-RAG-1C3C3C)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)

</div>

---

## 📖 О проекте

Каталог книг для библиотеки (CRUD, фильтрация, пагинация) расширен ML-частью:

- 🔎 **семантический поиск**: «книга про то, как не сойти с ума в одиночестве» найдёт нужное без точных слов;
- 🧭 **похожие книги** по смыслу описания;
- 🎯 **персональные рекомендации** по истории просмотров, лайков и покупок с учётом давности событий и разнообразием выдачи (MMR);
- 💬 **RAG-ассистент**: отвечает на вопросы по каталогу и ссылается на найденные книги;
- 🧪 **A/B-тест рекомендаций** прямо в Spring: детерминированное разбиение, отчёт с p-value и доверительным интервалом.

Spring Boot остаётся основным API. ML вынесен в отдельный Python-сервис, а при его недоступности каталог продолжает работать: рекомендации откатываются на популярные книги.

## 🧰 Технологии

| Слой | Технология |
|---|---|
| Backend | Java 21, Spring Boot 3.5 (Web, Data JPA, Validation), Hibernate, Lombok |
| База данных | PostgreSQL |
| ML-сервис | Python 3.12, FastAPI, Pydantic |
| Эмбеддинги | Hugging Face `sentence-transformers`, модель `intfloat/multilingual-e5-small` |
| Векторная БД | Qdrant (косинусная метрика) |
| RAG | LangGraph (граф `retrieve → generate / no_answer`), LangChain `ChatOpenAI` |
| LLM | любой OpenAI-совместимый API: OpenAI, vLLM, Ollama (через `OPENAI_BASE_URL`) |
| Инфраструктура | Docker, Docker Compose, GitHub Actions |
| Тесты | JUnit 5, Mockito, AssertJ; pytest |

## 🏗️ Архитектура

<div align="center">
  <img src="docs/architecture.svg" alt="Схема: клиент, Spring Boot, PostgreSQL, ML-сервис, Qdrant, LLM" width="900">
</div>

- **Spring Boot** хранит книги и события пользователей в PostgreSQL, раздаёт API, проводит A/B-эксперимент.
- **Индексация**: при создании, изменении и удалении книги Spring публикует событие, а после коммита транзакции асинхронно обновляет Qdrant. Это best-effort: если ML недоступен, каталог не страдает, а `POST /api/admin/reindex` перестраивает индекс целиком.
- **ML-сервис** считает эмбеддинги, ищет по Qdrant, строит рекомендации и отвечает через RAG.
- **Ошибки ML** превращаются в `503` (`application/problem+json`), ошибка LLM в `502`.

### Структура

```
book-catalog
├── docker-compose.yml, Dockerfile, .env.example
├── .github/workflows/ci.yml
├── src/main/java/ru/itmo/catalog
│   ├── domain/        Book, Interaction, Exposure и enum-ы
│   ├── dto/           запросы и ответы API
│   ├── ml/            MlClient, BookIndexer, события индексации
│   ├── repository/    Spring Data JPA
│   ├── service/       BookService, RecommendationService, ExperimentService, ExperimentStats ...
│   └── web/           контроллеры и ApiExceptionHandler
└── ml-service
    ├── app/           config, embedder, store, recsys, rag, main
    ├── data/books.json   48 книг для демо
    ├── tools/         evaluate.py (офлайн-метрики), seed.py (демо-данные), synthetic.py
    └── tests/         36 тестов
```

## ✅ Требования

- **JDK 21+** и **Maven 3.9+** (или IntelliJ IDEA)
- **Docker** с Docker Compose
- **Python 3.12** (только для запуска ML-сервиса и инструментов вне Docker)

## 🚀 Быстрый старт

### Вариант 1. Всё в Docker

```bash
cp .env.example .env          # по желанию: впиши OPENAI_API_KEY
docker compose up --build
```

Первая сборка долгая: скачивается PyTorch (CPU) и модель эмбеддингов, она запекается в образ. Приложение: **http://localhost:8080**.

### Вариант 2. Приложение из IDE, остальное в Docker

```bash
docker compose up -d db qdrant ml
mvn spring-boot:run
```

### Вариант 3. ML-сервис без Docker

```bash
cd ml-service
python -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt -r requirements-hf.txt
docker run -d -p 6333:6333 qdrant/qdrant:v1.15.0
uvicorn app.main:app --port 8000
```

Для быстрого запуска без скачивания модели: `EMBEDDER=hash uvicorn app.main:app --port 8000` (лексические эмбеддинги, качество поиска заметно хуже).

> ⚠️ **Порт БД теперь `5433`**, чтобы не конфликтовать с локальным PostgreSQL на `5432`. Он прописан в `docker-compose.yml` и `application.yml`.

### Демо-данные

```bash
cd ml-service
python -m tools.seed --users 200
```

Загружает 48 книг, синтетические события пользователей и запускает индексацию (нужен пустой каталог). Флаг `--simulate-ab` дополнительно **имитирует** клики по рекомендациям, чтобы заполнить отчёт эксперимента. Это симуляция, а не реальный A/B-тест.

## ⚙️ Конфигурация

**Spring** (`application.yml`, переопределяется переменными окружения):

| Параметр | По умолчанию |
|---|---|
| `spring.datasource.url` | `jdbc:postgresql://localhost:5433/catalog` |
| `ml.base-url` | `http://localhost:8000` |
| `ml.reindex-on-startup` | `false` (в compose `true`) |
| `ml.connect-timeout` / `ml.read-timeout` | `2s` / `60s` |
| `experiment.treatment-percent` | `50` |

**ML-сервис** (переменные окружения):

| Переменная | По умолчанию | Смысл |
|---|---|---|
| `QDRANT_URL` | не задана | адрес Qdrant; без неё индекс в памяти процесса |
| `EMBEDDER` | `hf` | `hf` или `hash` (для тестов) |
| `EMBEDDING_MODEL` | `intfloat/multilingual-e5-small` | модель Hugging Face |
| `OPENAI_API_KEY` | пусто | без ключа `/ask` возвращает только найденные книги |
| `OPENAI_BASE_URL` | пусто | адрес vLLM / Ollama / другого совместимого API |
| `LLM_MODEL` | `gpt-4o-mini` | имя модели |
| `RAG_TOP_K`, `RAG_MIN_SCORE` | `5`, `0.0` | число источников и порог релевантности |
| `HISTORY_HALF_LIFE_DAYS` | `30` | период полураспада веса события |

## 📡 API

Базовый CRUD и фильтрация книг (`/api/books`, параметры `title`, `author`, `genre`, `minPrice`, `maxPrice`, `yearFrom`, `yearTo`, `page`, `size`, `sort`) работают как раньше. В модель книги добавлено необязательное поле `description` (до 5000 символов): по нему строятся эмбеддинги.

| Метод | Путь | Описание |
|---|---|---|
| `GET` | `/api/books/semantic-search?q=...&limit=10` | Семантический поиск |
| `GET` | `/api/books/{id}/similar` | Похожие книги |
| `GET` | `/api/recommendations?userId=...&limit=10` | Рекомендации (A/B) |
| `POST` | `/api/assistant/ask` | Вопрос RAG-ассистенту |
| `POST` | `/api/interactions` | Записать событие пользователя |
| `GET` | `/api/experiments/recommendations` | Отчёт A/B-эксперимента |
| `POST` | `/api/admin/reindex` | Перестроить векторный индекс |

> ⚠️ `/api/admin/reindex` не защищён авторизацией. Для публичного развёртывания его нужно закрыть.

```bash
curl "http://localhost:8080/api/books/semantic-search?q=как+писать+чистый+код&limit=3"

curl -X POST http://localhost:8080/api/interactions -H "Content-Type: application/json" \
  -d '{"userId":"u1","bookId":1,"type":"LIKE"}'

curl "http://localhost:8080/api/recommendations?userId=u1&limit=5"

curl -X POST http://localhost:8080/api/assistant/ask -H "Content-Type: application/json" \
  -d '{"question":"Что почитать про алгоритмы?"}'
```

`type`: `VIEW`, `LIKE`, `PURCHASE`. Если событие порождено рекомендацией, передай `"source":"RECOMMENDATION"` и `"variant"` из ответа `/api/recommendations`: так оно попадёт в конверсию эксперимента.

Ответ `/api/recommendations`: `variant` (`CONTROL` или `TREATMENT`), `personalized` (`false` для популярных) и `items` с книгами и оценками.

ML-сервис имеет собственный API (документация Swagger: http://localhost:8000/docs): `GET /health`, `PUT /books`, `PUT|DELETE /books/{id}`, `POST /search`, `GET /books/{id}/similar`, `POST /recommend`, `POST /ask`.

## 🧠 Как это работает

**Рекомендации.** Профиль пользователя это нормированная сумма векторов книг из его истории с весами: просмотр 1, лайк 3, покупка 5, умноженными на затухание `0.5^(возраст / 30 дней)`. Кандидаты (ближайшие к профилю, без уже виденных) переранжируются алгоритмом **MMR**: `λ·релевантность − (1−λ)·сходство с уже выбранными`, где `1−λ` это параметр `diversity` (по умолчанию 0.3). Пользователи без истории получают популярные книги.

**RAG.** Граф LangGraph: `retrieve` достаёт книги из Qdrant, затем при наличии источников выше порога `generate` формирует ответ с ссылками `[id]`, иначе `no_answer`. Описания книг в промпте помечены как данные, а не инструкции. Без `OPENAI_API_KEY` возвращаются только источники.

**A/B-тест.** Пользователь попадает в группу по `hash(salt:userId) mod 100 < treatment-percent`, поэтому группа не меняется между запросами и перезапусками. Группа `CONTROL` видит популярные книги, `TREATMENT` ML-рекомендации. В эксперимент входят только пользователи с историей. Единица анализа пользователь, показ записывается один раз на пару (пользователь, группа). Конверсия: пользователь совершил событие с источником `RECOMMENDATION` после показа. Отчёт содержит абсолютный и относительный прирост, p-value двухвыборочного z-теста для долей и 95% доверительный интервал.

## 📊 Офлайн-оценка рекомендаций

```bash
cd ml-service
python -m tools.evaluate --embedder hash          # быстро
python -m tools.evaluate --embedder hf            # с реальной моделью
```

Метод: у каждого пользователя скрывается последнее положительное событие, по остальной истории строятся рекомендации. Метрики: HitRate@k, NDCG@k, Coverage, Diversity.

Результат на синтетических данных (оценено 412 из 1000 пользователей, 48 книг, `hf`-эмбеддинги multilingual-e5-small, k=10):

| Модель | HitRate@10 | NDCG@10 | Coverage | Diversity |
|---|---|---|---|---|
| popularity | 0.325 | 0.152 | 0.375 | 0.187 |
| content | 0.464 | 0.264 | 0.958 | 0.164 |
| content + MMR | 0.495 | 0.277 | 1.000 | 0.171 |

> ⚠️ Пользователи сгенерированы по любимым жанрам, поэтому цифры подтверждают, что пайплайн работает, и не доказывают качество на реальных данных.

## 🧪 Тесты и CI

```bash
mvn test                        # Java
cd ml-service && pytest -q      # Python, 36 тестов
```

GitHub Actions (`.github/workflows/ci.yml`): `mvn verify`, `pytest` + оценка рекомендаций, сборка Docker-образов.

## 🛠️ Решение проблем

| Симптом | Решение |
|---|---|
| `503` на семантическом поиске | ML-сервис не запущен или недоступен: проверь `http://localhost:8000/health` |
| Поиск пустой после запуска | Индекс не построен: `curl -X POST localhost:8080/api/admin/reindex` |
| `/assistant/ask` отвечает без текста (`llmEnabled: false`) | Не задан `OPENAI_API_KEY`: вернулись только источники |
| `502` на `/assistant/ask` | Ошибка LLM-провайдера: проверь ключ, `OPENAI_BASE_URL`, `LLM_MODEL` |
| `role "catalog" does not exist` | Приложение подключилось не к тому PostgreSQL: проверь порт `5433` и `docker compose ps` |
| Красный код в IDE | Включи Annotation Processing и плагин Lombok |
| Первая сборка `ml` очень долгая | Скачиваются PyTorch и модель, дальше слои берутся из кэша |

## 🧭 Планы развития

- [ ] Flyway вместо `ddl-auto: update`
- [ ] Интеграционные тесты на Testcontainers
- [ ] Авторизация для `/api/admin`
- [ ] PySpark и Airflow для пересчёта признаков и офлайн-метрик, когда данных станет заметно больше
- [ ] CLIP для поиска по обложкам
- [ ] Kubernetes-манифесты

> ℹ️ Схема БД создаётся автоматически (`ddl-auto: update`), что удобно для разработки, но для рабочей среды нужны миграции, а пароли надо вынести в переменные окружения.

## 🛡️ Мониторинг атак (`security-monitor/`)

Приложение пишет JSON-журнал запросов, монитор на Python читает его, применяет сигнатуры и пороги
(`monitor/rules.yml`, привязка к MITRE ATT&CK) и складывает алерты в PostgreSQL без дублей.
С `--baseline` дополнительно работает Isolation Forest, обученный на обычном трафике.

    docker compose up -d
    python security-monitor/monitor/simulate.py --url http://localhost:8080
    docker compose logs monitor

Без Docker: `cd security-monitor && python -m monitor.simulate > demo.jsonl && python -m monitor watch demo.jsonl --once`.

Правила проверены тестами на синтетическом трафике (30 обычных клиентов и 5 сценариев атак).
Это проверка логики, а не оценка точности на реальных данных. Проверяется только URL: тела POST-запросов не анализируются.

Ограничение модели аномалий на тестовом трафике: она находит клиентов, перебирающих пути, но пропускает
флуд одним запросом (его ловит пороговое правило) и может отметить обычного клиента.
