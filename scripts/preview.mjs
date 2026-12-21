import { createServer } from "node:http";
import app from "../worker/index.js";

const p = process.argv.indexOf("--port");
const port = Number((p >= 0 && process.argv[p + 1]) || process.env.PORT || 5173);

createServer(async (req, res) => {
  try {
    const reqHeaders = new Headers();
    for (const [key, value] of Object.entries(req.headers)) {
      if (Array.isArray(value)) {
        for (const item of value) reqHeaders.append(key, item);
      } else if (value !== undefined) {
        reqHeaders.set(key, value);
      }
    }
    const method = req.method || "GET";
    const init = { method, headers: reqHeaders };
    if (method !== "GET" && method !== "HEAD") {
      const chunks = [];
      for await (const chunk of req) chunks.push(chunk);
      init.body = Buffer.concat(chunks);
    }
    const r = await app.fetch(new Request(new URL(req.url || "/", "http://localhost:" + port), init));
    const setCookies = typeof r.headers.getSetCookie === "function" ? r.headers.getSetCookie() : [];
    const plainHeaders = {};
    for (const [k, v] of r.headers.entries()) {
      if (k.toLowerCase() !== "set-cookie") plainHeaders[k] = v;
    }
    if (setCookies.length) plainHeaders["set-cookie"] = setCookies;
    res.writeHead(r.status, plainHeaders);
    res.end(Buffer.from(await r.arrayBuffer()));
  } catch {
    res.writeHead(500);
    res.end("Erreur");
  }
}).listen(port, "0.0.0.0");
