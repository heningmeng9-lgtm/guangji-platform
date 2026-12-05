FROM python:3.12-slim
WORKDIR /app
COPY requirements.txt ./
# Public PyPI can time out from mainland cloud hosts during image builds.
# TUNA mirrors wheels and substantially improves deployment reliability.
RUN pip install --no-cache-dir --timeout 120 --retries 5 -i https://pypi.tuna.tsinghua.edu.cn/simple -r requirements.txt
COPY app ./app
RUN useradd --system --uid 10001 app && chown -R app:app /app
USER app
EXPOSE 8000
CMD ["uvicorn","app.main:app","--host","0.0.0.0","--port","8000"]
