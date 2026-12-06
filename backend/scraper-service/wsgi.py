from waitress import serve

from app import create_app
from app.config import ScraperSettings

settings = ScraperSettings.from_env()
app = create_app(settings=settings)

if __name__ == "__main__":
    serve(app, host=settings.host, port=settings.port)
