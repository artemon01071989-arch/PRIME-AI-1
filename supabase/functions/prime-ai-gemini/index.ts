import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json"
};
const reply = (status: number, payload: unknown) =>
  new Response(JSON.stringify(payload), { status, headers: cors });
const retryable = (status: number) => status === 429 || status >= 500;

type Result = { ok: true; answer: string; provider: string; model: string } |
  { ok: false; status: number; message: string };

async function gemini(key: string, messages: any[], system: string, model: string): Promise<Result> {
  const contents = messages.filter((m: any) => m?.role !== "system" &&
    typeof m?.content === "string" && m.content).map((m: any) => ({
      role: m.role === "assistant" ? "model" : "user",
      parts: [{ text: String(m.content) }]
    }));
  const r = await fetch("https://generativelanguage.googleapis.com/v1beta/models/" +
    model + ":generateContent", {
      method: "POST",
      headers: { "Content-Type": "application/json", "x-goog-api-key": key },
      body: JSON.stringify({
        systemInstruction: { parts: [{ text: system }] },
        contents,
        generationConfig: { temperature: 0.7, maxOutputTokens: 4096 }
      })
    });
  const raw = await r.text(); let j: any = {};
  try { j = JSON.parse(raw); } catch {}
  if (!r.ok) return { ok: false, status: r.status,
    message: j?.error?.message || "Gemini API error (" + r.status + ")" };
  if (j?.promptFeedback?.blockReason) return { ok: false, status: 400,
    message: "Запит відхилено політикою провайдера: " + j.promptFeedback.blockReason };
  const answer = (j?.candidates?.[0]?.content?.parts || []).map((p: any) => p.text || "").join("").trim();
  return answer ? { ok: true, answer, provider: "Google Gemini", model } :
    { ok: false, status: 502, message: "Gemini повернув порожню відповідь." };
}

async function compatible(name: string, key: string, url: string, model: string,
  messages: any[]): Promise<Result> {
  const ms = messages.filter((m: any) => ["system", "user", "assistant"].includes(String(m?.role)) &&
    typeof m?.content === "string" && m.content)
    .map((m: any) => ({ role: m.role, content: String(m.content) }));
  const headers: Record<string, string> = {
    "Content-Type": "application/json", "Authorization": "Bearer " + key
  };
  if (name === "OpenRouter") {
    headers["HTTP-Referer"] = "https://github.com/artemon01071989-arch/PRIME-AI-1";
    headers["X-Title"] = "PRIME AI";
  }
  const r = await fetch(url.replace(/\/$/, "") + "/chat/completions", {
    method: "POST", headers,
    body: JSON.stringify({ model, messages: ms, temperature: 0.7, max_tokens: 4096 })
  });
  const raw = await r.text(); let j: any = {};
  try { j = JSON.parse(raw); } catch {}
  if (!r.ok) return { ok: false, status: r.status,
    message: j?.error?.message || name + " API error (" + r.status + ")" };
  const answer = j?.choices?.[0]?.message?.content;
  return typeof answer === "string" && answer.trim() ?
    { ok: true, answer: answer.trim(), provider: name, model: j?.model || model } :
    { ok: false, status: 502, message: name + " повернув порожню відповідь." };
}

async function anthropic(key: string, messages: any[], system: string, model: string): Promise<Result> {
  const ms = messages.filter((m: any) => ["user", "assistant"].includes(String(m?.role)) &&
    typeof m?.content === "string" && m.content)
    .map((m: any) => ({ role: m.role, content: String(m.content) }));
  const r = await fetch("https://api.anthropic.com/v1/messages", {
    method: "POST",
    headers: { "content-type": "application/json", "x-api-key": key,
      "anthropic-version": "2023-06-01" },
    body: JSON.stringify({ model, max_tokens: 4096, temperature: 0.7, system, messages: ms })
  });
  const raw = await r.text(); let j: any = {};
  try { j = JSON.parse(raw); } catch {}
  if (!r.ok) return { ok: false, status: r.status,
    message: j?.error?.message || "Anthropic API error (" + r.status + ")" };
  const answer = (j?.content || []).filter((p: any) => p.type === "text")
    .map((p: any) => p.text || "").join("").trim();
  return answer ? { ok: true, answer, provider: "Anthropic", model: j?.model || model } :
    { ok: false, status: 502, message: "Anthropic повернув порожню відповідь." };
}

type Candidate = { id: string; name: string; key: string | undefined; run: () => Promise<Result> };

Deno.serve(async (req: Request) => {
  try {
    if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
    if (req.method !== "POST") return reply(405, { error: { message: "Method not allowed" } });
    const ip = req.headers.get("x-forwarded-for")?.split(",")[0]?.trim() || "unknown";
    const now = Date.now(), bucket = hits.get(ip);
    if (bucket && bucket.reset > now && bucket.count >= 15)
      return reply(429, { error: { message: "Забагато запитів. Спробуйте через хвилину." } });
    if (!bucket || bucket.reset <= now) hits.set(ip, { count: 1, reset: now + 60000 });
    else bucket.count++;

    let data: any;
    try { data = await req.json(); } catch {
      return reply(400, { error: { message: "Некоректний JSON." } });
    }
    const messages = Array.isArray(data?.messages) ? data.messages : [];
    if (!messages.length) return reply(400, { error: { message: "Немає повідомлень для AI." } });
    let system = "Ти PRIME AI — корисний помічник. Відповідай українською, чітко та без вигадування фактів.";
    for (const m of messages) if (m?.role === "system" && typeof m.content === "string") system = m.content;

    const selected = String(data?.provider || "auto").toLowerCase();
    const requestedModel = typeof data?.model === "string" ? data.model.trim().slice(0, 180) : "";
    const model = (id: string, fallback: string) => selected === id && requestedModel ? requestedModel : fallback;

    const configs = [
      { id: "gemini", name: "Google Gemini", key: Deno.env.get("GEMINI_API_KEY"),
        run: (m: string) => (key: string) => gemini(key, messages, system, m),
        model: model("gemini", Deno.env.get("GEMINI_MODEL") || "gemini-3.5-flash-lite") },
      { id: "openai", name: "OpenAI", key: Deno.env.get("OPENAI_API_KEY"),
        url: "https://api.openai.com/v1", model: model("openai", Deno.env.get("OPENAI_MODEL") || "gpt-4.1-mini") },
      { id: "groq", name: "Groq", key: Deno.env.get("GROQ_API_KEY"),
        url: "https://api.groq.com/openai/v1", model: model("groq", Deno.env.get("GROQ_MODEL") || "llama-3.3-70b-versatile") },
      { id: "openrouter", name: "OpenRouter", key: Deno.env.get("OPENROUTER_API_KEY"),
        url: "https://openrouter.ai/api/v1", model: model("openrouter", Deno.env.get("OPENROUTER_MODEL") || "openrouter/auto") },
      { id: "deepseek", name: "DeepSeek", key: Deno.env.get("DEEPSEEK_API_KEY"),
        url: "https://api.deepseek.com/v1", model: model("deepseek", Deno.env.get("DEEPSEEK_MODEL") || "deepseek-chat") },
      { id: "mistral", name: "Mistral", key: Deno.env.get("MISTRAL_API_KEY"),
        url: "https://api.mistral.ai/v1", model: model("mistral", Deno.env.get("MISTRAL_MODEL") || "mistral-small-latest") },
      { id: "xai", name: "xAI", key: Deno.env.get("XAI_API_KEY"),
        url: "https://api.x.ai/v1", model: model("xai", Deno.env.get("XAI_MODEL") || "grok-3-mini") },
      { id: "together", name: "Together AI", key: Deno.env.get("TOGETHER_API_KEY"),
        url: "https://api.together.xyz/v1", model: model("together", Deno.env.get("TOGETHER_MODEL") || "meta-llama/Llama-3.3-70B-Instruct-Turbo") },
      { id: "fireworks", name: "Fireworks AI", key: Deno.env.get("FIREWORKS_API_KEY"),
        url: "https://api.fireworks.ai/inference/v1", model: model("fireworks", Deno.env.get("FIREWORKS_MODEL") || "accounts/fireworks/models/llama-v3p3-70b-instruct") },
      { id: "cerebras", name: "Cerebras", key: Deno.env.get("CEREBRAS_API_KEY"),
        url: "https://api.cerebras.ai/v1", model: model("cerebras", Deno.env.get("CEREBRAS_MODEL") || "llama-3.3-70b") },
      { id: "perplexity", name: "Perplexity", key: Deno.env.get("PERPLEXITY_API_KEY"),
        url: "https://api.perplexity.ai", model: model("perplexity", Deno.env.get("PERPLEXITY_MODEL") || "sonar") },
      { id: "novita", name: "Novita AI", key: Deno.env.get("NOVITA_API_KEY"),
        url: "https://api.novita.ai/v3/openai", model: model("novita", Deno.env.get("NOVITA_MODEL") || "meta-llama/llama-3.1-70b-instruct") },
      { id: "sambanova", name: "SambaNova", key: Deno.env.get("SAMBANOVA_API_KEY"),
        url: "https://api.sambanova.ai/v1", model: model("sambanova", Deno.env.get("SAMBANOVA_MODEL") || "Meta-Llama-3.3-70B-Instruct") },
      { id: "anthropic", name: "Anthropic", key: Deno.env.get("ANTHROPIC_API_KEY"),
        model: model("anthropic", Deno.env.get("ANTHROPIC_MODEL") || "claude-3-5-haiku-latest") }
    ];

    const candidates: Candidate[] = configs.map((c: any) => ({
      id: c.id, name: c.name, key: c.key,
      run: () => c.id === "gemini" ? c.run(c.model)(c.key) :
        c.id === "anthropic" ? anthropic(c.key, messages, system, c.model) :
        compatible(c.name, c.key, c.url, c.model, messages)
    })).filter((c: Candidate) => Boolean(c.key));

    if (selected !== "auto" && !configs.some((c: any) => c.id === selected))
      return reply(400, { error: { message: "Невідомий AI-провайдер: " + selected } });
    const ordered = selected === "auto" ? candidates :
      [...candidates.filter(c => c.id === selected), ...candidates.filter(c => c.id !== selected)];
    if (!ordered.length) return reply(503, { error: { message: "Не налаштовано жодного AI-провайдера. Додайте API-ключі в Supabase → Edge Functions → Secrets." } });

    const failures: string[] = [];
    for (let i = 0; i < ordered.length; i++) {
      try {
        const result = await ordered[i].run();
        if (result.ok) return reply(200, {
          choices: [{ message: { role: "assistant", content: result.answer } }],
          provider: result.provider, model: result.model, fallbackUsed: i > 0
        });
        failures.push(ordered[i].name + ": " + result.message);
        if (!retryable(result.status)) return reply(result.status || 502, {
          error: { message: result.message }
        });
      } catch (e) { failures.push(ordered[i].name + ": " + String(e).slice(0, 160)); }
    }
    return reply(503, { error: { message: "Усі налаштовані AI-провайдери тимчасово недоступні. " + failures.join(" | ").slice(0, 650) } });
  } catch (e) {
    console.error("PRIME_AI_FUNCTION_ERROR", String(e));
    return reply(502, { error: { message: "Помилка сервера PRIME AI: " + String(e).slice(0, 260) } });
  }
});

// Per-instance request throttling to reduce abuse of the public Edge Function.
const hits = new Map<string, { count: number; reset: number }>();
