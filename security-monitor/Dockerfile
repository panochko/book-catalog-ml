FROM python:3.12-slim
WORKDIR /app
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY monitor monitor
RUN useradd --system monitor
USER monitor
CMD ["python", "-m", "monitor", "watch", "/logs/access.jsonl"]
