import os
import sqlite3
from typing import Optional
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel

DB_PATH = os.getenv("DB_PATH", "/data/users.db")
os.makedirs(os.path.dirname(DB_PATH), exist_ok=True)

app = FastAPI(title="Users API")

def get_conn():
    conn = sqlite3.connect(DB_PATH, check_same_thread=False)
    conn.row_factory = sqlite3.Row
    return conn

@app.on_event("startup")
def init_db():
    with get_conn() as conn:
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS users (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                email TEXT NOT NULL UNIQUE,
                password TEXT NOT NULL
            )
            """
        )
        conn.commit()

class UserIn(BaseModel):
    name: str
    email: str
    password: str

class UserUpdate(BaseModel):
    name: Optional[str] = None
    email: Optional[str] = None
    password: Optional[str] = None

@app.post("/users", status_code=201)
def create_user(user: UserIn):
    with get_conn() as conn:
        try:
            cur = conn.execute(
                "INSERT INTO users (name, email, password) VALUES (?, ?, ?)",
                (user.name, user.email, user.password),
            )
            conn.commit()
            row = conn.execute(
                "SELECT id, name, email FROM users WHERE id = ?", (cur.lastrowid,)
            ).fetchone()
            return dict(row)
        except sqlite3.IntegrityError:
            raise HTTPException(status_code=400, detail="Email already exists")

@app.get("/users")
def list_users():
    with get_conn() as conn:
        rows = conn.execute("SELECT id, name, email FROM users").fetchall()
        return [dict(r) for r in rows]

@app.get("/users/{user_id}")
def get_user(user_id: int):
    with get_conn() as conn:
        row = conn.execute(
            "SELECT id, name, email FROM users WHERE id = ?", (user_id,)
        ).fetchone()
        if not row:
            raise HTTPException(status_code=404, detail="User not found")
        return dict(row)

@app.put("/users/{user_id}")
def update_user(user_id: int, payload: UserUpdate):
    with get_conn() as conn:
        current = conn.execute(
            "SELECT id, name, email, password FROM users WHERE id = ?", (user_id,)
        ).fetchone()
        if not current:
            raise HTTPException(status_code=404, detail="User not found")

        name = payload.name if payload.name is not None else current["name"]
        email = payload.email if payload.email is not None else current["email"]
        password = payload.password if payload.password is not None else current["password"]

        try:
            conn.execute(
                "UPDATE users SET name = ?, email = ?, password = ? WHERE id = ?",
                (name, email, password, user_id),
            )
            conn.commit()
            row = conn.execute(
                "SELECT id, name, email FROM users WHERE id = ?", (user_id,)
            ).fetchone()
            return dict(row)
        except sqlite3.IntegrityError:
            raise HTTPException(status_code=400, detail="Email already exists")

@app.delete("/users/{user_id}")
def delete_user(user_id: int):
    with get_conn() as conn:
        cur = conn.execute("DELETE FROM users WHERE id = ?", (user_id,))
        conn.commit()
        if cur.rowcount == 0:
            raise HTTPException(status_code=404, detail="User not found")
        return {"deleted": True, "id": user_id}