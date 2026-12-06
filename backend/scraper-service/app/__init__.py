import logging
from flask import Flask

from app.config import ScraperSettings
from app.routes.health_routes import health_bp
from app.routes.scraper_routes import scraper_bp
from app.services.ev_boy_scraper_service import EvBoyScraperService


def create_app(
    settings: ScraperSettings | None = None,
    scraper_service: EvBoyScraperService | None = None,
) -> Flask:
    logging.basicConfig(
        level=logging.INFO,
        format="%(asctime)s %(levelname)s [%(name)s] %(message)s",
    )
    resolved_settings = settings or ScraperSettings.from_env()
    resolved_scraper = scraper_service or EvBoyScraperService(resolved_settings)

    app = Flask(__name__)
    app.extensions["scraper_settings"] = resolved_settings
    app.extensions["ev_boy_scraper_service"] = resolved_scraper

    app.register_blueprint(health_bp)
    app.register_blueprint(scraper_bp)
    return app
