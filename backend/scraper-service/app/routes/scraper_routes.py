import hmac
from flask import Blueprint, current_app, jsonify, request

from app.services.ev_boy_scraper_service import ScrapeInProgressError, UpstreamScrapeError

scraper_bp = Blueprint("scraper", __name__, url_prefix="/api/v1/scrape")


@scraper_bp.post("/ev-boy")
def scrape_ev_boy():
    settings = current_app.extensions["scraper_settings"]
    expected_key = settings.api_key
    if expected_key:
        supplied_key = request.headers.get("X-Scraper-Key", "")
        if not hmac.compare_digest(supplied_key, expected_key):
            return jsonify({"success": False, "message": "Invalid scraper API key"}), 401

    request_id = request.headers.get("X-Request-ID")
    scraper_service = current_app.extensions["ev_boy_scraper_service"]
    try:
        payload = scraper_service.scrape(request_id=request_id)
        return jsonify(payload), 200
    except ScrapeInProgressError as exc:
        return jsonify({"success": False, "message": str(exc)}), 409
    except UpstreamScrapeError as exc:
        return jsonify({"success": False, "message": str(exc)}), 502
