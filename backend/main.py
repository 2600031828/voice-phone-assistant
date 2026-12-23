import json
import os
from dotenv import load_dotenv
from fastapi import FastAPI, HTTPException
from google import genai
from google.genai import types
from pydantic import BaseModel

load_dotenv()

api_key = os.getenv("GEMINI_API_KEY")
client = genai.Client(api_key=api_key) if api_key else None

app = FastAPI(title="Voice Phone Assistant Backend")

SYSTEM_PROMPT = """
You are a phone voice assistant parser. Convert the user's command into strict JSON:
{
  "action": "set_alarm" | "send_text" | "reply",
  "hour": int or null,
  "minute": int or null,
  "recipient": string or null,
  "message": string or null,
  "spoken_reply": string
}
Always return valid JSON only.
"""


class CommandRequest(BaseModel):
    text: str


@app.get("/")
def health_check():
    return {"status": "ok"}


@app.post("/command")
def handle_command(req: CommandRequest):
    if client is None:
        raise HTTPException(status_code=500, detail="GEMINI_API_KEY is not set")

    response = client.models.generate_content(
        model="gemini-3.5-flash-lite",
        contents=req.text,
        config=types.GenerateContentConfig(
            system_instruction=SYSTEM_PROMPT,
            response_mime_type="application/json",
            temperature=0.1,
        ),
    )
    return json.loads(response.text)
