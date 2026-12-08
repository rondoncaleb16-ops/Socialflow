const FIREBASE_PROJECT_ID = "gen-lang-client-0851180110";
const JWK_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

const CATALOG = {
  PRO: { amount: "4.99", title: "Creador Pro", isPlanUpgrade: true },
  AGENCY: { amount: "14.99", title: "Estudio / Agencia", isPlanUpgrade: true },
  PACK_15: { amount: "1.99", title: "+15 Publicaciones", isPlanUpgrade: false },
  PACK_50: { amount: "4.49", title: "+50 Publicaciones", isPlanUpgrade: false },
  PACK_150: { amount: "9.99", title: "+150 Publicaciones", isPlanUpgrade: false },
};

const ALLOWED_ASSETS = ["USDT", "TON", "USDC"];
let cachedKeys = null;
let cachedKeysExpiresAt = 0;

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const useTestnet = String(env.CRYPTO_PAY_USE_TESTNET || "").toLowerCase() === "true";
    const cryptoApiBase = useTestnet
      ? "https://testnet-pay.crypt.bot/api"
      : "https://pay.crypt.bot/api";

    if (request.method === "GET" && (url.pathname === "/" || url.pathname === "/health")) {
      return jsonResponse({
        ok: true,
        service: "socialflow-pay",
        testnet: useTestnet,
        configured: Boolean(env.CRYPTO_PAY_API_TOKEN),
      });
    }

    if (request.method !== "POST") {
      return jsonResponse({ ok: false, error: "METHOD_NOT_ALLOWED" }, 405);
    }

    if (!env.CRYPTO_PAY_API_TOKEN) {
      return jsonResponse({ ok: false, error: "MISSING_CRYPTO_PAY_TOKEN_ON_SERVER" }, 500);
    }

    const authHeader = request.headers.get("Authorization") || "";
    const idToken = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
    if (!idToken) {
      return jsonResponse({ ok: false, error: "UNAUTHORIZED" }, 401);
    }

    let uid;
    try {
      const claims = await verifyFirebaseIdToken(idToken);
      uid = claims.sub;
    } catch (err) {
      return jsonResponse({ ok: false, error: "INVALID_FIREBASE_TOKEN" }, 401);
    }

    let body = {};
    try {
      body = await request.json();
    } catch {
      return jsonResponse({ ok: false, error: "INVALID_JSON" }, 400);
    }

    if (url.pathname === "/create-invoice") {
      const itemId = String(body.itemId || "");
      const catalogItem = CATALOG[itemId];
      if (!catalogItem) {
        return jsonResponse({ ok: false, error: "UNKNOWN_ITEM" }, 400);
      }

      const preferred = ALLOWED_ASSETS.includes(body.preferredAsset)
        ? body.preferredAsset
        : "USDT";
      const acceptedAssets = [
        preferred,
        ...ALLOWED_ASSETS.filter((asset) => asset !== preferred),
      ].join(",");

      const cryptoRes = await fetch(`${cryptoApiBase}/createInvoice`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "Crypto-Pay-API-Token": env.CRYPTO_PAY_API_TOKEN,
        },
        body: JSON.stringify({
          currency_type: "fiat",
          fiat: "USD",
          amount: catalogItem.amount,
          accepted_assets: acceptedAssets,
          description: `SocialFlow - ${catalogItem.title}`,
          payload: `${uid}:${itemId}`,
          expires_in: 3600,
        }),
      });

      const cryptoData = await cryptoRes.json();
      const invoice = cryptoData?.result;
      const payUrl = invoice?.bot_invoice_url || invoice?.pay_url;
      if (!cryptoData?.ok || !invoice || !payUrl) {
        return jsonResponse(
          { ok: false, error: cryptoData?.error?.name || "CRYPTO_PAY_CREATE_FAILED" },
          502
        );
      }

      return jsonResponse({
        ok: true,
        invoiceId: invoice.invoice_id,
        itemId,
        itemTitle: catalogItem.title,
        isPlanUpgrade: catalogItem.isPlanUpgrade,
        asset: preferred,
        usdAmount: catalogItem.amount,
        payUrl,
      });
    }

    if (url.pathname === "/check-invoice") {
      const invoiceId = Number(body.invoiceId);
      if (!Number.isInteger(invoiceId) || invoiceId <= 0) {
        return jsonResponse({ ok: false, error: "INVALID_INVOICE_ID" }, 400);
      }

      const cryptoRes = await fetch(`${cryptoApiBase}/getInvoices`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "Crypto-Pay-API-Token": env.CRYPTO_PAY_API_TOKEN,
        },
        body: JSON.stringify({ invoice_ids: [invoiceId] }),
      });

      const cryptoData = await cryptoRes.json();
      if (!cryptoData?.ok) {
        return jsonResponse(
          { ok: false, error: cryptoData?.error?.name || "CRYPTO_PAY_QUERY_FAILED" },
          502
        );
      }

      const invoice = (cryptoData.result?.items || []).find(
        (item) => Number(item.invoice_id) === invoiceId
      );
      if (!invoice) {
        return jsonResponse({ ok: false, error: "INVOICE_NOT_FOUND" }, 404);
      }

      const payload = String(invoice.payload || "");
      if (!payload.startsWith(`${uid}:`)) {
        return jsonResponse({ ok: false, error: "INVOICE_USER_MISMATCH" }, 403);
      }

      const itemId = payload.slice(uid.length + 1);
      const catalogItem = CATALOG[itemId];
      if (!catalogItem) {
        return jsonResponse({ ok: false, error: "UNKNOWN_ITEM_PAYLOAD" }, 400);
      }

      return jsonResponse({
        ok: true,
        invoiceId,
        status: String(invoice.status || "active"),
        itemId,
        isPlanUpgrade: catalogItem.isPlanUpgrade,
        paidAsset: invoice.paid_asset || invoice.asset || "USDT",
        usdAmount: catalogItem.amount,
      });
    }

    return jsonResponse({ ok: false, error: "NOT_FOUND" }, 404);
  },
};

function jsonResponse(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function base64UrlToUint8Array(input) {
  const normalized = input.replace(/-/g, "+").replace(/_/g, "/");
  const padded = normalized + "=".repeat((4 - (normalized.length % 4)) % 4);
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

async function getGoogleJwks() {
  const now = Date.now();
  if (cachedKeys && now < cachedKeysExpiresAt) {
    return cachedKeys;
  }
  const res = await fetch(JWK_URL);
  if (!res.ok) {
    throw new Error("Failed to fetch Google JWKs");
  }
  const cacheControl = res.headers.get("cache-control") || "";
  const match = cacheControl.match(/max-age=(\d+)/);
  const maxAgeSeconds = match ? Number(match[1]) : 3600;
  const data = await res.json();
  cachedKeys = data.keys || [];
  cachedKeysExpiresAt = now + maxAgeSeconds * 1000;
  return cachedKeys;
}

async function verifyFirebaseIdToken(token) {
  const parts = token.split(".");
  if (parts.length !== 3) {
    throw new Error("Malformed JWT");
  }
  const [headerB64, payloadB64, signatureB64] = parts;
  const header = JSON.parse(new TextDecoder().decode(base64UrlToUint8Array(headerB64)));
  const payload = JSON.parse(new TextDecoder().decode(base64UrlToUint8Array(payloadB64)));

  if (header.alg !== "RS256" || !header.kid) {
    throw new Error("Unsupported JWT algorithm");
  }

  const keys = await getGoogleJwks();
  const jwk = keys.find((k) => k.kid === header.kid);
  if (!jwk) {
    throw new Error("Signing key not found");
  }

  const cryptoKey = await crypto.subtle.importKey(
    "jwk",
    jwk,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"]
  );

  const signedContent = new TextEncoder().encode(`${headerB64}.${payloadB64}`);
  const signature = base64UrlToUint8Array(signatureB64);
  const valid = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", cryptoKey, signature, signedContent);
  if (!valid) {
    throw new Error("Invalid signature");
  }

  const nowSec = Math.floor(Date.now() / 1000);
  if (payload.aud !== FIREBASE_PROJECT_ID) {
    throw new Error("Invalid audience");
  }
  if (payload.iss !== `https://securetoken.google.com/${FIREBASE_PROJECT_ID}`) {
    throw new Error("Invalid issuer");
  }
  if (typeof payload.exp !== "number" || payload.exp <= nowSec) {
    throw new Error("Token expired");
  }
  if (typeof payload.sub !== "string" || payload.sub.length === 0) {
    throw new Error("Missing subject");
  }
  return payload;
}
