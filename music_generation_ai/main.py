import sys

import uvicorn
from fastapi import FastAPI

from app.api import router as api_router

# The logs contain Vietnamese text, which the default Windows encoding cannot write
sys.stdout.reconfigure(encoding="utf-8", errors="replace")

# No CORS setup: browsers talk to the backend, and only the backend calls this service.
app = FastAPI(title="Music Generation API")
app.include_router(api_router)

if __name__ == "__main__":
    uvicorn.run("main:app", host="127.0.0.1", port=8000)
