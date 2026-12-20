FROM python:3.12-slim
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1 OVERDRIVE_DATA_DIR=/var/lib/overdrive
WORKDIR /app
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY main.py .
RUN mkdir -p /var/lib/overdrive && useradd --system --uid 10001 overdrive && chown -R overdrive:overdrive /var/lib/overdrive /app
USER overdrive
EXPOSE 8080
CMD ["uvicorn","main:app","--host","0.0.0.0","--port","8080"]
