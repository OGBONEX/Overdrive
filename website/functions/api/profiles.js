// Public, unverified skin-studio profiles.
// Storage uses the PROFILES KV namespace when present, otherwise the existing TICKETS_DB D1 binding.
const reply = (data, status = 200) => new Response(JSON.stringify(data), {
  status,
  headers: { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" }
});

let d1SchemaReady;

async function ensureD1Schema(db) {
  if (!d1SchemaReady) {
    d1SchemaReady = db.prepare(`
      CREATE TABLE IF NOT EXISTS astrax_public_profiles (
        name TEXT PRIMARY KEY COLLATE NOCASE,
        skin TEXT NOT NULL DEFAULT '',
        cape TEXT NOT NULL DEFAULT '',
        model TEXT NOT NULL DEFAULT 'wide',
        wear_cape INTEGER NOT NULL DEFAULT 1,
        updated_at TEXT NOT NULL
      )
    `).run().catch(error => {
      d1SchemaReady = null;
      throw error;
    });
  }
  await d1SchemaReady;
}

const validName = name => typeof name === "string" && /^[A-Za-z0-9_]{3,16}$/.test(name);

function validPng(data, width, height) {
  if (data === "") return true;
  const prefix = "data:image/png;base64,";
  if (typeof data !== "string" || data.length > 1500000 || !data.startsWith(prefix)) return false;

  try {
    const base64 = data.slice(prefix.length);
    if (!/^[A-Za-z0-9+/]+={0,2}$/.test(base64)) return false;
    const bytes = atob(base64);
    if (bytes.length < 33 || bytes.length > 1048576) return false;
    if (bytes.slice(0, 8) !== "\x89PNG\r\n\x1a\n" || bytes.slice(12, 16) !== "IHDR") return false;

    const readUint32 = offset =>
      (bytes.charCodeAt(offset) * 0x1000000) +
      (bytes.charCodeAt(offset + 1) << 16) +
      (bytes.charCodeAt(offset + 2) << 8) +
      bytes.charCodeAt(offset + 3);

    return readUint32(16) === width && readUint32(20) === height;
  } catch {
    return false;
  }
}

async function getProfile(env, name) {
  const key = "profile:" + name.toLowerCase();
  if (env.PROFILES) return env.PROFILES.get(key, "json");

  if (!env.TICKETS_DB) throw new Error("No shared profile storage binding is configured.");
  await ensureD1Schema(env.TICKETS_DB);
  const row = await env.TICKETS_DB.prepare(
    "SELECT name, skin, cape, model, wear_cape FROM astrax_public_profiles WHERE name = ? COLLATE NOCASE"
  ).bind(name).first();

  return row ? {
    name: row.name,
    skin: row.skin || "",
    cape: row.cape || "",
    model: row.model === "slim" ? "slim" : "wide",
    wearCape: row.wear_cape !== 0
  } : null;
}

async function saveProfile(env, profile) {
  const key = "profile:" + profile.name.toLowerCase();
  if (env.PROFILES) {
    await env.PROFILES.put(key, JSON.stringify(profile));
    return;
  }

  if (!env.TICKETS_DB) throw new Error("No shared profile storage binding is configured.");
  await ensureD1Schema(env.TICKETS_DB);
  await env.TICKETS_DB.prepare(`
    INSERT INTO astrax_public_profiles (name, skin, cape, model, wear_cape, updated_at)
    VALUES (?, ?, ?, ?, ?, ?)
    ON CONFLICT(name) DO UPDATE SET
      skin = excluded.skin,
      cape = excluded.cape,
      model = excluded.model,
      wear_cape = excluded.wear_cape,
      updated_at = excluded.updated_at
  `).bind(
    profile.name,
    profile.skin,
    profile.cape,
    profile.model,
    profile.wearCape ? 1 : 0,
    new Date().toISOString()
  ).run();
}

export async function onRequest({ request, env }) {
  const url = new URL(request.url);

  if (request.method === "GET") {
    const name = url.searchParams.get("name");
    if (!validName(name)) return reply({ error: "Enter a valid Minecraft name." }, 400);

    try {
      const profile = await getProfile(env, name);
      return profile ? reply(profile) : reply({ error: "Profile not found." }, 404);
    } catch {
      return reply({
        error: "Shared profile storage is unavailable. Check the PROFILES KV or TICKETS_DB binding."
      }, 503);
    }
  }

  if (request.method === "POST") {
    if (request.headers.get("Origin") !== url.origin) {
      return reply({ error: "Invalid origin." }, 403);
    }

    const contentLength = Number(request.headers.get("Content-Length") || 0);
    if (contentLength > 3000000) return reply({ error: "Profile is too large." }, 413);

    let data;
    try {
      data = await request.json();
    } catch {
      return reply({ error: "Invalid profile." }, 400);
    }

    if (!validName(data?.name)) {
      return reply({ error: "Use 3–16 letters, numbers or underscores." }, 400);
    }
    if (!validPng(data.skin, 64, 64) || !validPng(data.cape, 64, 32)) {
      return reply({ error: "Skin must be a 64×64 PNG and cape must be a 64×32 PNG, each smaller than 1 MB." }, 400);
    }

    const profile = {
      name: data.name,
      skin: data.skin,
      cape: data.cape,
      model: data.model === "slim" ? "slim" : "wide",
      wearCape: data.wearCape !== false
    };

    try {
      await saveProfile(env, profile);
      return reply(profile);
    } catch {
      return reply({
        error: "Could not save the shared profile. Check the PROFILES KV or TICKETS_DB binding."
      }, 503);
    }
  }

  return reply({ error: "Method not allowed." }, 405);
}
