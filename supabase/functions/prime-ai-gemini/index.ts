import "jsr:@supabase/functions-js/edge-runtime.d.ts";
const cors = {"Access-Control-Allow-Origin":"*","Access-Control-Allow-Headers":"authorization, x-client-info, apikey, content-type","Access-Control-Allow-Methods":"POST, OPTIONS","Content-Type":"application/json"};
const reply=(status:number,payload:unknown)=>new Response(JSON.stringify(payload),{status,headers:cors});
// Basic abuse protection for the public Edge Function; this is not a content filter.
const hits = new Map<string,{count:number;reset:number}>();
const retryable=(status:number)=>status===429||status>=500;
async function gemini(key:string,messages:any[],system:string){
 const model=Deno.env.get("GEMINI_MODEL")||"gemini-3.5-flash-lite";
 const contents=messages.filter((m:any)=>m?.role!=="system"&&typeof m?.content==="string"&&m.content).map((m:any)=>({role:m.role==="assistant"?"model":"user",parts:[{text:String(m.content)}]}));
 const r=await fetch("https://generativelanguage.googleapis.com/v1beta/models/"+model+":generateContent",{method:"POST",headers:{"Content-Type":"application/json","x-goog-api-key":key},body:JSON.stringify({systemInstruction:{parts:[{text:system}]},contents,generationConfig:{temperature:0.7,maxOutputTokens:4096}})});
 const raw=await r.text();let j:any={};try{j=JSON.parse(raw)}catch{}
 if(!r.ok)return {ok:false,status:r.status,message:j?.error?.message||"Gemini API error ("+r.status+")"};
 if(j?.promptFeedback?.blockReason)return {ok:false,status:400,message:"Запит відхилено політикою провайдера: "+j.promptFeedback.blockReason};
 const answer=(j?.candidates?.[0]?.content?.parts||[]).map((p:any)=>p.text||"").join("").trim();
 return answer?{ok:true,answer,provider:"Gemini",model}:{ok:false,status:502,message:"Gemini повернув порожню відповідь."};
}
async function compatible(provider:string,key:string,url:string,model:string,messages:any[]){
 const ms=messages.filter((m:any)=>["system","user","assistant"].includes(String(m?.role))&&typeof m?.content==="string"&&m.content).map((m:any)=>({role:m.role,content:String(m.content)}));
 const headers:Record<string,string>={"Content-Type":"application/json","Authorization":"Bearer "+key};
 if(provider==="OpenRouter"){headers["HTTP-Referer"]="https://github.com/artemon01071989-arch/PRIME-AI-1";headers["X-Title"]="PRIME AI";}
 const r=await fetch(url+"/chat/completions",{method:"POST",headers,body:JSON.stringify({model,messages:ms,temperature:0.7,max_tokens:4096})});
 const raw=await r.text();let j:any={};try{j=JSON.parse(raw)}catch{}
 if(!r.ok)return {ok:false,status:r.status,message:j?.error?.message||provider+" API error ("+r.status+")"};
 const answer=j?.choices?.[0]?.message?.content;
 return typeof answer==="string"&&answer.trim()?{ok:true,answer:answer.trim(),provider,model}:{ok:false,status:502,message:provider+" повернув порожню відповідь."};
}
Deno.serve(async(req:Request)=>{
 try{
  if(req.method==="OPTIONS")return new Response("ok",{headers:cors});
  if(req.method!=="POST")return reply(405,{error:{message:"Method not allowed"}});
  const ip=req.headers.get("x-forwarded-for")?.split(",")[0]?.trim()||"unknown",now=Date.now(),bucket=hits.get(ip);
  if(bucket&&bucket.reset>now&&bucket.count>=15)return reply(429,{error:{message:"Забагато запитів. Спробуйте через хвилину."}});
  if(!bucket||bucket.reset<=now)hits.set(ip,{count:1,reset:now+60000});else bucket.count++;
  let data:any;try{data=await req.json()}catch{return reply(400,{error:{message:"Некоректний JSON."}})}
  const messages=Array.isArray(data?.messages)?data.messages:[];
  if(!messages.length)return reply(400,{error:{message:"Немає повідомлень для AI."}});
  let system="Ти PRIME AI — корисний помічник. Відповідай українською, чітко та без вигадування фактів.";
  for(const m of messages)if(m?.role==="system"&&typeof m.content==="string")system=m.content;
  const providers:Array<()=>Promise<any>>=[];
  const g=Deno.env.get("GEMINI_API_KEY");if(g)providers.push(()=>gemini(g,messages,system));
  const o=Deno.env.get("OPENAI_API_KEY");if(o)providers.push(()=>compatible("OpenAI",o,"https://api.openai.com/v1",Deno.env.get("OPENAI_MODEL")||"gpt-4.1-mini",messages));
  const q=Deno.env.get("GROQ_API_KEY");if(q)providers.push(()=>compatible("Groq",q,"https://api.groq.com/openai/v1",Deno.env.get("GROQ_MODEL")||"llama-3.3-70b-versatile",messages));
  const ro=Deno.env.get("OPENROUTER_API_KEY");if(ro)providers.push(()=>compatible("OpenRouter",ro,"https://openrouter.ai/api/v1",Deno.env.get("OPENROUTER_MODEL")||"openrouter/auto",messages));
  if(!providers.length)return reply(503,{error:{message:"Не налаштовано AI-провайдерів. Додайте ключі у Supabase Secrets."}});
  const failures:string[]=[];
  for(let i=0;i<providers.length;i++){
   try{
    const result=await providers[i]();
    if(result.ok)return reply(200,{choices:[{message:{role:"assistant",content:result.answer}}],provider:result.provider,model:result.model,fallbackUsed:i>0});
    failures.push(result.message||"Невідома помилка");
    // Never switch providers after policy refusals, invalid requests, or auth errors.
    if(!retryable(result.status))return reply(result.status||502,{error:{message:result.message||"Запит відхилено провайдером."}});
   }catch(e){failures.push(String(e).slice(0,180))}
  }
  return reply(503,{error:{message:"Усі налаштовані AI-провайдери тимчасово недоступні. "+failures.join(" | ").slice(0,700)}});
 }catch(e){console.error("PRIME_AI_FUNCTION_ERROR",String(e));return reply(502,{error:{message:"Помилка сервера PRIME AI: "+String(e).slice(0,300)}})}
});