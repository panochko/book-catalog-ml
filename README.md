<div align="center">

# 📚 Book Catalog + ML

**A book catalog REST service with semantic search, recommendations, a RAG assistant and an A/B test**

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

## 📖 About the project

A library book catalog (CRUD, filtering, pagination) extended with an ML part:

- 🔎 **semantic search**: “a book about how not to lose your mind in solitude” finds what you need without exact words;
- 🧭 **similar books** by the meaning of their descriptions;
- 🎯 **personalized recommendations** from the history of views, likes and purchases, accounting for event age and result diversity (MMR);
- 💬 **RAG assistant**: answers questions about the catalog and cites the books it found;
- 🧪 **A/B test of recommendations** right in Spring: deterministic split, a report with p-value and confidence interval.

Spring Boot remains the main API. ML lives in a separate Python service, and if it is unavailable the catalog keeps working: recommendations fall back to popular books.

## 🧰 Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.5 (Web, Data JPA, Validation), Hibernate, Lombok |
| Database | PostgreSQL |
| ML service | Python 3.12, FastAPI, Pydantic |
| Embeddings | Hugging Face `sentence-transformers`, model `intfloat/multilingual-e5-small` |
| Vector DB | Qdrant (cosine metric) |
| RAG | LangGraph (graph `retrieve → generate / no_answer`), LangChain `ChatOpenAI` |
| LLM | any OpenAI-compatible API: OpenAI, vLLM, Ollama (via `OPENAI_BASE_URL`) |
| Infrastructure | Docker, Docker Compose, GitHub Actions |
| Tests | JUnit 5, Mockito, AssertJ; pytest |

## 🏗️ Architecture

<div align="center">
  <img src="docs/architecture.svg" alt="Diagram: client, Spring Boot, PostgreSQL, ML service, Qdrant, LLM" width="900">
</div>

- **Spring Boot** stores books and user events in PostgreSQL, serves the API and runs the A/B experiment.
- **Indexing**: when a book is created, changed or deleted, Spring publishes an event and, after the transaction commits, updates Qdrant asynchronously. This is best-effort: if ML is unavailable the catalog is unaffected, and `POST /api/admin/reindex` rebuilds the whole index.
- **The ML service** computes embeddings, searches Qdrant, builds recommendations and answers via RAG.
- **ML errors** become `503` (`application/problem+json`), an LLM error becomes `502`.

### Structure

```
book-catalog
├── docker-compose.yml, Dockerfile, .env.example
├── .github/workflows/ci.yml
├── src/main/java/ru/itmo/catalog
│   ├── domain/        Book, Interaction, Exposure and enums
│   ├── dto/           API requests and responses
│   ├── ml/            MlClient, BookIndexer, indexing events
│   ├── repository/    Spring Data JPA
│   ├── service/       BookService, RecommendationService, ExperimentService, ExperimentStats ...
│   └── web/           controllers and ApiExceptionHandler
└── ml-service
    ├── app/           config, embedder, store, recsys, rag, main
    ├── data/books.json   48 demo books (in Russian)
    ├── tools/         evaluate.py (offline metrics), seed.py (demo data), synthetic.py
    └── tests/         36 tests
```

## ✅ Requirements

- **JDK 21+** and **Maven 3.9+** (or IntelliJ IDEA)
- **Docker** with Docker Compose
- **Python 3.12** (only for running the ML service and tools outside Docker)

## 🚀 Quick start

### Option 1. Everything in Docker

```bash
cp .env.example .env          # optional: set OPENAI_API_KEY
docker compose up --build
```

The first build takes a while: PyTorch (CPU) and the embedding model are downloaded, and the model is baked into the image. Application: **http://localhost:8080**.

### Option 2. Application from the IDE, the rest in Docker

```bash
docker compose up -d db qdrant ml
mvn spring-boot:run
```

### Option 3. ML service without Docker

```bash
cd ml-service
python -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt -r requirements-hf.txt
docker run -d -p 6333:6333 qdrant/qdrant:v1.15.0
uvicorn app.main:app --port 8000
```

For a quick start without downloading the model: `EMBEDDER=hash uvicorn app.main:app --port 8000` (lexical embeddings, noticeably worse search quality).

> ⚠️ **The DB port is now `5433`** to avoid conflicting with a local PostgreSQL on `5432`. It is set in `docker-compose.yml` and `application.yml`.

### Demo data

```bash
cd ml-service
python -m tools.seed --users 200
```

Loads 48 books and synthetic user events and starts indexing (requires an empty catalog). The `--simulate-ab` flag additionally **simulates** clicks on recommendations to fill the experiment report. This is a simulation, not a real A/B test.

## ⚙️ Configuration

**Spring** (`application.yml`, overridable with environment variables):

| Parameter | Default |
|---|---|
| `spring.datasource.url` | `jdbc:postgresql://localhost:5433/catalog` |
| `ml.base-url` | `http://localhost:8000` |
| `ml.reindex-on-startup` | `false` (`true` in compose) |
| `ml.connect-timeout` / `ml.read-timeout` | `2s` / `60s` |
| `experiment.treatment-percent` | `50` |

**ML service** (environment variables):

| Variable | Default | Meaning |
|---|---|---|
| `QDRANT_URL` | not set | Qdrant address; without it the index lives in process memory |
| `EMBEDDER` | `hf` | `hf` or `hash` (for tests) |
| `EMBEDDING_MODEL` | `intfloat/multilingual-e5-small` | Hugging Face model |
| `OPENAI_API_KEY` | empty | without a key `/ask` returns only the books found |
| `OPENAI_BASE_URL` | empty | address of vLLM / Ollama / another compatible API |
| `LLM_MODEL` | `gpt-4o-mini` | model name |
| `RAG_TOP_K`, `RAG_MIN_SCORE` | `5`, `0.0` | number of sources and relevance threshold |
| `HISTORY_HALF_LIFE_DAYS` | `30` | half-life of an event's weight |

## 📡 API

Basic CRUD and book filtering (`/api/books`, parameters `title`, `author`, `genre`, `minPrice`, `maxPrice`, `yearFrom`, `yearTo`, `page`, `size`, `sort`) work as before. The book model gained an optional `description` field (up to 5000 characters): embeddings are built from it.

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/books/semantic-search?q=...&limit=10` | Semantic search |
| `GET` | `/api/books/{id}/similar` | Similar books |
| `GET` | `/api/recommendations?userId=...&limit=10` | Recommendations (A/B) |
| `POST` | `/api/assistant/ask` | Question to the RAG assistant |
| `POST` | `/api/interactions` | Record a user event |
| `GET` | `/api/experiments/recommendations` | A/B experiment report |
| `POST` | `/api/admin/reindex` | Rebuild the vector index |

> ⚠️ `/api/admin/reindex` is not protected by authorization. It must be locked down for a public deployment.

```bash
curl "http://localhost:8080/api/books/semantic-search?q=how+to+write+clean+code&limit=3"

curl -X POST http://localhost:8080/api/interactions -H "Content-Type: application/json" \
  -d '{"userId":"u1","bookId":1,"type":"LIKE"}'

curl "http://localhost:8080/api/recommendations?userId=u1&limit=5"

curl -X POST http://localhost:8080/api/assistant/ask -H "Content-Type: application/json" \
  -d '{"question":"What should I read about algorithms?"}'
```

`type`: `VIEW`, `LIKE`, `PURCHASE`. If an event was triggered by a recommendation, pass `"source":"RECOMMENDATION"` and the `"variant"` from the `/api/recommendations` response: this way it counts toward the experiment conversion.

The `/api/recommendations` response: `variant` (`CONTROL` or `TREATMENT`), `personalized` (`false` for popular books) and `items` with books and scores.

The ML service has its own API (Swagger docs: http://localhost:8000/docs): `GET /health`, `PUT /books`, `PUT|DELETE /books/{id}`, `POST /search`, `GET /books/{id}/similar`, `POST /recommend`, `POST /ask`.

## 🧠 How it works

**Recommendations.** A user profile is the normalized sum of the vectors of books in their history with weights: view 1, like 3, purchase 5, multiplied by the decay `0.5^(age / 30 days)`. Candidates (nearest to the profile, excluding already seen ones) are re-ranked with **MMR**: `λ·relevance − (1−λ)·similarity to already selected`, where `1−λ` is the `diversity` parameter (0.3 by default). Users without history get popular books.

**RAG.** A LangGraph graph: `retrieve` pulls books from Qdrant, then, if there are sources above the threshold, `generate` produces an answer with `[id]` citations, otherwise `no_answer`. Book descriptions are marked in the prompt as data, not instructions. Without `OPENAI_API_KEY` only the sources are returned.

**A/B test.** A user is assigned to a group by `hash(salt:userId) mod 100 < treatment-percent`, so the group does not change between requests and restarts. The `CONTROL` group sees popular books, `TREATMENT` sees ML recommendations. Only users with history take part in the experiment. The unit of analysis is the user, and an exposure is recorded once per (user, group) pair. Conversion: the user performed an event with source `RECOMMENDATION` after the exposure. The report contains absolute and relative lift, the p-value of a two-sample z-test for proportions and a 95% confidence interval.

## 📊 Offline evaluation of recommendations

```bash
cd ml-service
python -m tools.evaluate --embedder hash          # fast
python -m tools.evaluate --embedder hf            # with the real model
```

Method: each user's last positive event is held out and recommendations are built from the rest of the history. Metrics: HitRate@k, NDCG@k, Coverage, Diversity.

Result on synthetic data (412 of 1000 users evaluated, 48 books, `hf` embeddings multilingual-e5-small, k=10):

| Model | HitRate@10 | NDCG@10 | Coverage | Diversity |
|---|---|---|---|---|
| popularity | 0.325 | 0.152 | 0.375 | 0.187 |
| content | 0.464 | 0.264 | 0.958 | 0.164 |
| content + MMR | 0.495 | 0.277 | 1.000 | 0.171 |

> ⚠️ The users were generated from favorite genres, so the numbers confirm that the pipeline works and do not prove quality on real data.

## 🧪 Tests and CI

```bash
mvn test                        # Java
cd ml-service && pytest -q      # Python, 36 tests
```

GitHub Actions (`.github/workflows/ci.yml`): `mvn verify`, `pytest` + recommendation evaluation, Docker image builds.

## 🛠️ Troubleshooting

| Symptom | Solution |
|---|---|
| `503` on semantic search | The ML service is not running or unreachable: check `http://localhost:8000/health` |
| Search is empty after startup | The index is not built: `curl -X POST localhost:8080/api/admin/reindex` |
| `/assistant/ask` returns no text (`llmEnabled: false`) | `OPENAI_API_KEY` is not set: only sources were returned |
| `502` on `/assistant/ask` | LLM provider error: check the key, `OPENAI_BASE_URL`, `LLM_MODEL` |
| `role "catalog" does not exist` | The application connected to the wrong PostgreSQL: check port `5433` and `docker compose ps` |
| Red code in the IDE | Enable Annotation Processing and the Lombok plugin |
| The first `ml` build is very slow | PyTorch and the model are being downloaded; later the layers come from cache |

## 🧭 Roadmap

- [ ] Flyway instead of `ddl-auto: update`
- [ ] Integration tests with Testcontainers
- [ ] Authorization for `/api/admin`
- [ ] PySpark and Airflow for recomputing features and offline metrics once there is noticeably more data
- [ ] CLIP for search by book covers
- [ ] Kubernetes manifests

> ℹ️ The DB schema is created automatically (`ddl-auto: update`), which is convenient for development, but production needs migrations, and passwords must be moved to environment variables.

## 🛡️ Attack monitoring (`security-monitor/`)

The application writes a JSON request log; a Python monitor reads it, applies signatures and thresholds
(`monitor/rules.yml`, mapped to MITRE ATT&CK) and stores alerts in PostgreSQL without duplicates.
With `--baseline`, an Isolation Forest trained on normal traffic also runs.

    docker compose up -d
    python security-monitor/monitor/simulate.py --url http://localhost:8080
    docker compose logs monitor

Without Docker: `cd security-monitor && python -m monitor.simulate > demo.jsonl && python -m monitor watch demo.jsonl --once`.

The rules are verified by tests on synthetic traffic (30 normal clients and 5 attack scenarios).
This checks the logic; it is not an estimate of accuracy on real data. Only the URL is checked: POST request bodies are not analyzed.

Limitation of the anomaly model on test traffic: it finds clients enumerating paths, but misses
a flood of a single request (the threshold rule catches it) and may flag a normal client.
