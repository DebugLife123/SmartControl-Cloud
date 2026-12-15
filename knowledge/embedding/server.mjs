import http from 'node:http';
import { fileURLToPath } from 'node:url';
import { pipeline, env } from '@huggingface/transformers';

env.allowRemoteModels = false;
env.localModelPath = fileURLToPath(new URL('./.models/', import.meta.url));
const encoder = await pipeline('feature-extraction', 'bge-small-zh-v1.5', {dtype:'q8', device:'cpu'});
const model = 'bge-small-zh-v1.5-q8';
http.createServer(async (request, response) => {
  response.setHeader('Content-Type','application/json');
  if (request.method !== 'POST' || request.url !== '/v1/embeddings') {
    response.writeHead(404).end('{}'); return;
  }
  try {
    let body = '';
    for await (const chunk of request) {
      body += chunk;
      if (Buffer.byteLength(body) > 65536) { response.writeHead(413).end('{}'); return; }
    }
    const payload = JSON.parse(body);
    const texts = Array.isArray(payload.input) ? payload.input : [payload.input];
    if (payload.model !== model || !texts.length || texts.length>16 || texts.some(t=>typeof t!=='string'||t.length>4096)) {
      response.writeHead(400).end('{}'); return;
    }
    const vectors = await encoder(texts, {pooling:'cls', normalize:true});
    const data = vectors.tolist().map((embedding,index)=>({object:'embedding',index,embedding}));
    response.end(JSON.stringify({object:'list',model,data,usage:{prompt_tokens:0,total_tokens:0}}));
  } catch { response.writeHead(503).end('{"error":"Embedding unavailable"}'); }
}).listen(18119,'127.0.0.1',()=>console.log('BGE embeddings ready on 127.0.0.1:18119'));
