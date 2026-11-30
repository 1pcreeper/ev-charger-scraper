from datetime import datetime
from typing import Annotated
from pydantic import BaseModel, BeforeValidator, Field


def make_naive(v: any) -> datetime:
    """Parses incoming datetime data and strips away all time zone data."""
    # 1. Convert string/input into a standard datetime object
    if not isinstance(v, datetime):
        # Handles ISO 8601 strings (like "2026-07-17T15:30:00Z")
        v = datetime.fromisoformat(str(v).replace("Z", "+00:00"))

    # 2. Drop the timezone information completely
    return v.replace(tzinfo=None)


# Create a reusable type alias for your DTOs
NaiveDateTime = Annotated[datetime, BeforeValidator(make_naive)]
