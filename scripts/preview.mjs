import {createServer} from "node:http";
import app from "../worker/index.js";
const p=process.argv.indexOf("--port");const port=Number((p>=0&&process.argv[p+1])||process.env.PORT||5173);
createServer(async (req,res)=>{try{const r=await app.fetch(new Request(new URL(req.url,"http://localhost:"+port),{method:req.method}));res.writeHead(r.status,Object.fromEntries(r.headers));res.end(Buffer.from(await r.arrayBuffer()));}catch{res.writeHead(500);res.end("Erreur");}}).listen(port,"0.0.0.0");
