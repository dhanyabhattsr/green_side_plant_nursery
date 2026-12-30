/**
 * Offline MongoDB JSON -> MySQL SQL Migration Script
 * --------------------------------------------------
 * Zero external dependencies (uses only built-in Node.js fs/path).
 *
 * Looks for JSON exports in:
 *   1. green-side-java/database/Plant_Nursery_Migration/
 *   2. green-side-java/database/mongo_export/
 *
 * Supports both MongoDB Compass filenames (e.g. plant_nursery.products.json)
 * and short filenames (e.g. products.json), as well as MongoDB Extended JSON
 * ($oid / $date) and standard JSON arrays.
 *
 * Run:
 *   node green-side-java/database/migrate_json_to_sql.js
 *
 * Then execute the generated migration_data.sql in MySQL Workbench AFTER schema.sql.
 */

const fs = require("fs");
const path = require("path");

const CANDIDATE_DIRS = [
  path.join(__dirname, "Plant_Nursery_Migration"),
  path.join(__dirname, "mongo_export")
];
const EXPORT_DIR = CANDIDATE_DIRS.find(d => fs.existsSync(d)) || CANDIDATE_DIRS[0];
const OUTPUT_FILE = path.join(__dirname, "migration_data.sql");

function readJsonArray(candidateNames) {
  for (const filename of candidateNames) {
    const filePath = path.join(EXPORT_DIR, filename);
    if (!fs.existsSync(filePath)) continue;

    const raw = fs.readFileSync(filePath, "utf8").trim();
    if (!raw) return { file: filename, rows: [] };

    try {
      const parsed = JSON.parse(raw);
      return { file: filename, rows: Array.isArray(parsed) ? parsed : [parsed] };
    } catch {
      // Fallback for newline-delimited JSON (mongoexport default)
      const rows = raw
        .split(/\r?\n/)
        .map(line => line.trim())
        .filter(Boolean)
        .map(line => JSON.parse(line));
      return { file: filename, rows };
    }
  }
  console.log(`[skip] None of [${candidateNames.join(", ")}] found in ${EXPORT_DIR}`);
  return { file: null, rows: [] };
}

function extractOid(value) {
  if (!value) return null;
  if (typeof value === "string") return value;
  if (typeof value === "object" && value.$oid) return String(value.$oid);
  return String(value);
}

function extractDate(value) {
  if (!value) return null;
  const raw = typeof value === "object" && value.$date ? value.$date : value;
  const date = new Date(raw);
  if (Number.isNaN(date.getTime())) return null;
  return date.toISOString().slice(0, 19).replace("T", " ");
}

function sqlString(value) {
  if (value === null || value === undefined) return "NULL";
  const escaped = String(value)
    .replace(/\\/g, "\\\\")
    .replace(/'/g, "\\'")
    .replace(/\r/g, "\\r")
    .replace(/\n/g, "\\n")
    .replace(/\0/g, "\\0");
  return `'${escaped}'`;
}

function sqlNumber(value, fallback = 0) {
  const num = Number(value);
  return Number.isFinite(num) ? String(num) : String(fallback);
}

function generateSql() {
  console.log(`Reading exports from: ${EXPORT_DIR}`);

  const usersData = readJsonArray(["plant_nursery.users.json", "users.json"]);
  const productsData = readJsonArray(["plant_nursery.products.json", "products.json"]);
  const ordersData = readJsonArray(["plant_nursery.orders.json", "orders.json"]);
  const contactsData = readJsonArray(["plant_nursery.contacts.json", "contacts.json"]);

  const users = usersData.rows;
  const products = productsData.rows;
  const orders = ordersData.rows;
  const contacts = contactsData.rows;

  const userMongoIds = new Set(users.map(u => extractOid(u._id)).filter(Boolean));
  const lines = [
    "-- =====================================================================",
    "-- Generated MongoDB -> MySQL Migration Script for Green Side Nursery",
    `-- Source folder: ${EXPORT_DIR}`,
    `-- Generated at: ${new Date().toISOString()}`,
    "-- Run schema.sql first, then execute this script in MySQL Workbench.",
    "-- =====================================================================",
    "",
    "USE plant_nursery;",
    "START TRANSACTION;",
    ""
  ];

  let usersInserted = 0;
  let productsInserted = 0;
  let ordersInserted = 0;
  let ordersSkipped = 0;
  let orderItemsInserted = 0;
  let contactsInserted = 0;

  // 1. Users
  lines.push("-- ---- USERS ----");
  const hashPrefixes = new Set();
  for (const u of users) {
    const mongoId = extractOid(u._id);
    const name = u.name || "";
    const email = (u.email || "").trim().toLowerCase();
    const passwordHash = u.password || u.passwordHash || "";
    if (!email || !passwordHash) continue;
    hashPrefixes.add(String(passwordHash).slice(0, 4));

    lines.push(
      `INSERT IGNORE INTO users (mongo_id, name, email, password_hash) VALUES (` +
      `${sqlString(mongoId)}, ${sqlString(name)}, ${sqlString(email)}, ${sqlString(passwordHash)});`
    );
    usersInserted++;
  }
  lines.push("");

  // 2. Products
  lines.push("-- ---- PRODUCTS ----");
  for (const p of products) {
    const mongoId = extractOid(p._id);
    const name = p.name || "";
    const price = sqlNumber(p.price, 0);
    const image = p.image || "";
    const description = p.description || "";
    if (!name) continue;

    lines.push(
      `INSERT INTO products (mongo_id, name, price, image, description) VALUES (` +
      `${sqlString(mongoId)}, ${sqlString(name)}, ${price}, ${sqlString(image)}, ${sqlString(description)}) ` +
      `ON DUPLICATE KEY UPDATE name = VALUES(name), price = VALUES(price), ` +
      `image = VALUES(image), description = VALUES(description);`
    );
    productsInserted++;
  }
  lines.push("");

  // 3. Orders & Order Items
  lines.push("-- ---- ORDERS & ORDER ITEMS ----");
  for (const o of orders) {
    const userMongoId = extractOid(o.user);
    if (!userMongoId || !userMongoIds.has(userMongoId)) {
      ordersSkipped++;
      continue;
    }

    const total = sqlNumber(o.totalAmount, 0);
    const paymentMethod = (o.paymentMethod && String(o.paymentMethod).trim()) || "Cash on Delivery";
    const paymentInfo = o.paymentInfo ? String(o.paymentInfo).trim() : "";
    const createdAt = extractDate(o.createdAt);
    const createdCol = createdAt ? ", created_at" : "";
    const createdVal = createdAt ? `, ${sqlString(createdAt)}` : "";

    lines.push(
      `INSERT INTO orders (user_id, total_amount, payment_method, payment_info, status${createdCol}) ` +
      `SELECT id, ${total}, ${sqlString(paymentMethod)}, ${sqlString(paymentInfo)}, 'PLACED'${createdVal} ` +
      `FROM users WHERE mongo_id = ${sqlString(userMongoId)} LIMIT 1;`
    );
    lines.push("SET @last_order_id = LAST_INSERT_ID();");

    const items = Array.isArray(o.items) ? o.items : [];
    for (const item of items) {
      const itemMongoId = extractOid(item._id || item.productId);
      const itemName = item.name || item.productName || "Unknown Plant";
      const unitPrice = sqlNumber(item.price ?? item.unitPrice, 0);
      const qty = Math.max(1, parseInt(item.quantity, 10) || 1);

      const productIdExpr = itemMongoId
        ? `(SELECT id FROM products WHERE mongo_id = ${sqlString(itemMongoId)} LIMIT 1)`
        : "NULL";

      lines.push(
        `INSERT INTO order_items (order_id, product_id, product_name, unit_price, quantity) ` +
        `SELECT @last_order_id, ${productIdExpr}, ${sqlString(itemName)}, ${unitPrice}, ${qty} ` +
        `WHERE @last_order_id > 0;`
      );
      orderItemsInserted++;
    }
    lines.push("");
    ordersInserted++;
  }

  // 4. Contacts
  lines.push("-- ---- CONTACTS ----");
  for (const c of contacts) {
    const name = c.name || "";
    const email = (c.email || "").trim().toLowerCase();
    const message = c.message || "";
    if (!name || !email || !message) continue;

    lines.push(
      `INSERT INTO contacts (name, email, message) VALUES (` +
      `${sqlString(name)}, ${sqlString(email)}, ${sqlString(message)});`
    );
    contactsInserted++;
  }
  lines.push("");
  lines.push("COMMIT;");
  lines.push("");

  fs.writeFileSync(OUTPUT_FILE, lines.join("\n"), "utf8");
  console.log(`Generated: ${OUTPUT_FILE}`);
  console.log(`Users:       ${usersInserted} (bcrypt prefixes: ${[...hashPrefixes].join(", ") || "none"})`);
  console.log(`Products:    ${productsInserted}`);
  console.log(`Orders:      ${ordersInserted} (skipped missing/orphan user: ${ordersSkipped})`);
  console.log(`Order Items: ${orderItemsInserted}`);
  console.log(`Contacts:    ${contactsInserted}`);
}

generateSql();
