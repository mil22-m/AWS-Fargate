const fs = require("fs");
const path = require("path");
const express = require("express");
const Database = require("better-sqlite3");

const dbPath = process.env.DB_PATH || "/data/products.db";
fs.mkdirSync(path.dirname(dbPath), { recursive: true });

const db = new Database(dbPath);
db.exec(`
  CREATE TABLE IF NOT EXISTS products (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    price REAL NOT NULL,
    description TEXT NOT NULL,
    stock INTEGER NOT NULL
  )
`);

const app = express();
app.use(express.json());

app.post("/products", (req, res) => {
  const { name, price, description = "", stock = 0 } = req.body;
  if (!name || price === undefined) {
    return res.status(400).json({ error: "name and price are required" });
  }
  const stmt = db.prepare(
    "INSERT INTO products (name, price, description, stock) VALUES (?, ?, ?, ?)"
  );
  const info = stmt.run(name, Number(price), description, Number(stock));
  const created = db
    .prepare("SELECT id, name, price, description, stock FROM products WHERE id = ?")
    .get(info.lastInsertRowid);
  return res.status(201).json(created);
});

app.get("/products", (req, res) => {
  const rows = db
    .prepare("SELECT id, name, price, description, stock FROM products")
    .all();
  return res.json(rows);
});

app.get("/products/:id", (req, res) => {
  const id = Number(req.params.id);
  const product = db
    .prepare("SELECT id, name, price, description, stock FROM products WHERE id = ?")
    .get(id);
  if (!product) {
    return res.status(404).json({ error: "Product not found" });
  }
  return res.json(product);
});

app.put("/products/:id", (req, res) => {
  const id = Number(req.params.id);
  const current = db
    .prepare("SELECT id, name, price, description, stock FROM products WHERE id = ?")
    .get(id);
  if (!current) {
    return res.status(404).json({ error: "Product not found" });
  }

  const name = req.body.name ?? current.name;
  const price = req.body.price !== undefined ? Number(req.body.price) : current.price;
  const description = req.body.description ?? current.description;
  const stock = req.body.stock !== undefined ? Number(req.body.stock) : current.stock;

  db.prepare(
    "UPDATE products SET name = ?, price = ?, description = ?, stock = ? WHERE id = ?"
  ).run(name, price, description, stock, id);

  const updated = db
    .prepare("SELECT id, name, price, description, stock FROM products WHERE id = ?")
    .get(id);
  return res.json(updated);
});

app.delete("/products/:id", (req, res) => {
  const id = Number(req.params.id);
  const info = db.prepare("DELETE FROM products WHERE id = ?").run(id);
  if (info.changes === 0) {
    return res.status(404).json({ error: "Product not found" });
  }
  return res.json({ deleted: true, id });
});

app.listen(8003, "0.0.0.0", () => {
  console.log("Products API listening on :8003");
});