import uvicorn
from handlers.migration import run_migrations
from config.env import BACKEND_SERVER_PORT


def main() -> None:
    print("🚀 Starting FastAPI AI Worker...")
    uvicorn.run("handlers.server:app", host="0.0.0.0",
                port=8000, reload=True)


if __name__ == "__main__":
    main()
