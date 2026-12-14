import { serve } from "@hono/node-server";
import { readFile } from "node:fs/promises";
import path from "node:path";
import { createApp } from "./app.ts";
import { openDatabase } from "./db.ts";

const port = Number(process.env.PORT ?? 8787);
const dbFile = process.env.TASKO_DB ?? path.resolve("data/tasko.db");
const clientRoot = path.resolve(process.env.TASKO_CLIENT ?? "client/dist");

const types: Record<string, string> = {
  ".html": "text/html; charset=utf-8",
  ".js": "text/javascript; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".svg": "image/svg+xml",
  ".woff": "font/woff",
  ".woff2": "font/woff2",
  ".ttf": "font/ttf",
  ".png": "image/png",
  ".json": "application/json; charset=utf-8",
  ".ico": "image/x-icon",
  ".webmanifest": "application/manifest+json",
};

const app = createApp(openDatabase(dbFile));

app.get("*", async (c) => {
  if (c.req.path.startsWith("/api")) return c.json({ error: "Not found." }, 404);
  const root = clientRoot;
  const requestPath = c.req.path === "/" ? "/index.html" : c.req.path;
  const target = path.resolve(root, `.${requestPath}`);
  const inside = target === root || target.startsWith(`${root}${path.sep}`);
  const ext = path.extname(target).toLowerCase();
  if (inside && ext && types[ext]) {
    try {
      const data = await readFile(target);
      const headers: Record<string, string> = { "content-type": types[ext] };
      // Keep the service worker fresh so iOS/Safari pick up PWA updates.
      if (requestPath === "/sw.js" || requestPath === "/registerSW.js" || requestPath === "/manifest.webmanifest") {
        headers["cache-control"] = "no-cache";
      }
      return c.body(data, 200, headers);
    } catch {
      if (ext !== ".html") return c.text("Not found.", 404);
    }
  }
  try {
    const html = await readFile(path.join(root, "index.html"));
    return c.html(html.toString());
  } catch {
    return c.text("Tasko client is not built.", 404);
  }
});

serve({ fetch: app.fetch, port, hostname: "0.0.0.0" }, (info) => {
  console.log(`Tasko listening on http://${info.address}:${info.port}`);
});
