from flask import Blueprint, current_app, jsonify

health_bp = Blueprint("health", __name__)


@health_bp.get("/health")
def health():
    scraper_service = current_app.extensions["ev_boy_scraper_service"]
    return jsonify({
        "status": "UP",
        "busy": scraper_service.is_busy,
    }), 200
