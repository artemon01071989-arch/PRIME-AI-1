import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};
const reply = (status: number, payload: unknown) =>
  new Response(JSON.stringify(payload), { status, headers: cors });

function extractPromptAndReferences(data: any) {
  const prompt = String(data?.prompt || "").trim().slice(0, 5000);
  const parts = Array.isArray(data?.contents?.[0]?.parts) ? data.contents[0].parts : [];
  const textPart = parts.find((p: any) => typeof p?.text === "string");
  const finalPrompt = prompt || String(textPart?.text || "").trim().slice(0, 5000);
  const references = parts
    .filter((p: any) => p?.inlineData?.data && String(p?.inlineData?.mimeType || "").startsWith("image/"))
    .slice(0, 10)
    .map((p: any) => ({
      type: "image_url",
      image_url: {
        url: `data:${p.inlineData.mimeType};base64,${p.inlineData.data}`,
      },
    }));
  return { prompt: finalPrompt, references, parts };
}

async function openRouterImage(apiKey: string, prompt: string, references: any[]) {
  const upstream = await fetch("https://openrouter.ai/api/v1/images", {
    method: "POST",
    headers: {
      "Authorization": `Bearer ${apiKey}`,
      "Content-Type": "application/json",
      "X-Title": "PRIME AI",
    },
    body: JSON.stringify({
      model: "bytedance-seed/seedream-5-5",
      prompt,
      ...(references.length ? { input_references: references } : {}),
      resolution: "1K",
      output_format: "png",
      n: 1,
    }),
    signal: AbortSignal.timeout(120000),
  });
  const raw = await upstream.text();
  let result: any;
  try { result = JSON.parse(raw); } catch {
    throw Object.assign(new Error("OpenRouter повернув некоректну відповідь."), { status: 502 });
  }
  if (!upstream.ok) {
    const message = result?.error?.message || result?.message || `OpenRouter Image API (${upstream.status}).`;
    throw Object.assign(new Error(String(message).slice(0, 700)), { status: upstream.status });
  }
  const image = result?.data?.[0];
  if (!image?.b64_json) {
    throw Object.assign(new Error("OpenRouter не повернув дані зображення."), { status: 502 });
  }
  return {
    imageBase64: image.b64_json,
    mimeType: image.media_type || "image/png",
    text: "Зображення створено через OpenRouter.",
  };
}

async function geminiImage(apiKey: string, prompt: string, parts: any[]) {
  const model = "gemini-2.5-flash-image";
  const safeParts = parts.length ? parts : [{ text: prompt }];
  const upstream = await fetch(
    "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent",
    {
      method: "POST",
      headers: { "Content-Type": "application/json", "x-goog-api-key": apiKey },
      body: JSON.stringify({
        contents: [{ role: "user", parts: safeParts }],
        generationConfig: { responseModalities: ["TEXT", "IMAGE"] },
      }),
      signal: AbortSignal.timeout(120000),
    }
  );
  const raw = await upstream.text();
  let result: any;
  try { result = JSON.parse(raw); } catch {
    throw Object.assign(new Error("Gemini повернув некоректну відповідь."), { status: 502 });
  }
  if (!upstream.ok) {
    const message = result?.error?.message || `Gemini Image API (${upstream.status}).`;
    throw Object.assign(new Error(String(message).slice(0, 700)), { status: upstream.status });
  }
  const outputParts = result?.candidates?.[0]?.content?.parts || [];
  const imagePart = outputParts.find((p: any) => p?.inlineData?.data);
  const text = outputParts.filter((p: any) => p?.text).map((p: any) => p.text).join("\n").slice(0, 1000);
  if (!imagePart) {
    throw Object.assign(new Error(text || "Gemini не повернув зображення."), { status: 502 });
  }
  return {
    imageBase64: imagePart.inlineData.data,
    mimeType: imagePart.inlineData.mimeType || "image/png",
    text,
  };
}

Deno.serve(async (req: Request) => {
  try {
    if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
    if (req.method !== "POST") return reply(405, { error: { message: "Method not allowed" } });

    let data: any;
    try { data = await req.json(); } catch {
      return reply(400, { error: { message: "Некоректний JSON." } });
    }
    const { prompt, references, parts } = extractPromptAndReferences(data);
    if (!prompt) return reply(400, { error: { message: "Опишіть зображення." } });
    if (JSON.stringify(data).length > 12_000_000) {
      return reply(413, { error: { message: "Зображення завелике для обробки. Виберіть фото до 8 МБ." } });
    }

    const openRouterKey = Deno.env.get("OPENROUTER_API_KEY");
    const geminiKey = Deno.env.get("GEMINI_API_KEY");
    let lastError: any = null;

    // Prefer the separately configured image provider so Gemini quota exhaustion does not block photo work.
    if (openRouterKey) {
      try {
        const result = await openRouterImage(openRouterKey, prompt, references);
        return reply(200, result);
      } catch (e: any) {
        lastError = e;
        const status = Number(e?.status || 502);
        // Do not route policy/authentication errors to another provider.
        if (![402, 429, 500, 502, 503, 504].includes(status)) {
          console.log("PRIME_AI_IMAGE_OPENROUTER_ERROR", JSON.stringify({ status, message: String(e?.message || e).slice(0, 250) }));
          return reply(status, { error: { message: String(e?.message || e).slice(0, 700) } });
        }
      }
    }

    if (geminiKey) {
      try {
        const result = await geminiImage(geminiKey, prompt, parts);
        return reply(200, result);
      } catch (e: any) {
        lastError = e;
      }
    }

    if (!openRouterKey && !geminiKey) {
      return reply(503, { error: { message: "Не налаштовано провайдер зображень. Додайте OPENROUTER_API_KEY у Supabase Secrets або GEMINI_API_KEY." } });
    }

    const status = Number(lastError?.status || 502);
    const message = String(lastError?.message || "Не вдалося створити зображення.").slice(0, 700);
    console.log("PRIME_AI_IMAGE_ERROR", JSON.stringify({ status, message: message.slice(0, 250) }));
    if (status === 429) {
      return reply(429, { error: { message: "Вичерпано квоту обох доступних провайдерів. Перевірте баланс і ліміти API." } });
    }
    return reply(status, { error: { message } });
  } catch (e) {
    console.error("PRIME_AI_IMAGE_FUNCTION_ERROR", String(e));
    return reply(502, { error: { message: "Помилка сервера генерації: " + String(e).slice(0, 250) } });
  }
});