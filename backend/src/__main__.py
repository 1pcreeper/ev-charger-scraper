import uvicorn
from handlers.migration import run_migrations
from config.env import BACKEND_SERVER_PORT


def main() -> None:
    print("🚀 Running database migrations...")
    run_migrations()
    print("🚀 Starting FastAPI AI Worker...")
    uvicorn.run("handlers.server:app", host="0.0.0.0",
                port=BACKEND_SERVER_PORT, reload=True)


if __name__ == "__main__":
    main()
