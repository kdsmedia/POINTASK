const crypto = require("crypto");
const admin = require("firebase-admin");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { logger } = require("firebase-functions");
const { SecretManagerServiceClient } = require("@google-cloud/secret-manager");

const secretManager = new SecretManagerServiceClient();

const ADMIN_EMAIL = "appsidhanie@gmail.com";
const DEFAULT_GEMINI_MODEL = "gemini-4-hydrogen";
const BOT_EMAIL_DOMAIN = "bot.internal";
const BOT_SECRET_ID = "pointask-gemini-api-key";
const WIB_OFFSET_MS = 7 * 60 * 60 * 1000;
const ACTIVITY_KEYS = ["checkin", "task", "bonus", "exchangePoints", "editProfile", "referral"];
const ACTIVITY_LABELS = {
  checkin: "CHECK-IN",
  task: "TASK / TUGAS",
  bonus: "HALAMAN BONUS",
  exchangePoints: "TUKAR POIN",
  editProfile: "EDIT PROFIL",
  referral: "REFERRAL",
};
const DEFAULT_PERMISSIONS = {
  checkin: true,
  task: true,
  bonus: true,
  exchangePoints: true,
  editProfile: true,
  referral: true,
};
const DEFAULT_BOT_SETTINGS = {
  requestsPerMinute: 10,
  requestsPerDay: 200,
  activityDelaySeconds: 60,
  maxActiveBots: 5,
  maxTokensPerRequest: 512,
  stopped: false,
};
const FIRST_NAMES = [
  "Rizky", "Dinda", "Fajar", "Nabila", "Aditya", "Siti", "Reza", "Citra",
  "Andi", "Bunga", "Dimas", "Ayu", "Hendra", "Intan", "Joko", "Kirana",
  "Lukman", "Maya", "Naufal", "Olivia", "Putra", "Rina", "Sandi", "Tiara",
  "Umar", "Vina", "Wahyu", "Yulia", "Zaki", "Amelia", "Bagas", "Dewi",
];
const LAST_NAMES = [
  "Firmansyah", "Maharani", "Ramadhan", "Putri", "Pratama", "Amelia",
  "Saputra", "Lestari", "Hidayat", "Permata", "Kurniawan", "Anggraini",
  "Santoso", "Wulandari", "Setiawan", "Puspita", "Nugraha", "Safitri",
  "Maulana", "Rahmawati", "Suryana", "Oktaviani", "Pradana", "Salsabila",
];
const PERSONALITIES = [
  "Ramah dan mudah bergaul", "Santai namun tetap fokus", "Humoris dan ringan",
  "Pendiam tetapi teliti", "Aktif dan cepat tanggap", "Informatif dan terstruktur",
  "Suka membantu", "Profesional dan sopan", "Kreatif dan ekspresif",
  "Suka berdiskusi",
];
const LANGUAGE_STYLES = [
  "Bahasa Indonesia sehari-hari yang sopan", "Kalimat singkat dan jelas",
  "Santai dengan sapaan hangat", "Formal namun tidak kaku",
  "Ramah dengan sedikit humor", "To the point dan mudah dipahami",
];
const TOPICS = [
  "penggunaan aplikasi", "tips menyelesaikan tugas", "fitur bonus",
  "profil dan akun", "panduan check-in", "informasi umum PoinTask",
];
const RESPONSE_STYLES = [
  "ringkas dengan langkah praktis", "penjelasan bertahap", "jawaban singkat dan langsung",
  "contoh sederhana", "ringkasan poin-poin",
];

function wibDate(now) {
  return new Date(now + WIB_OFFSET_MS).toISOString().slice(0, 10);
}

function isAdminRequest(request) {
  return Boolean(
    request.auth &&
    request.auth.token &&
    (
      (request.auth.token.email === ADMIN_EMAIL && request.auth.token.email_verified === true) ||
      request.auth.token.admin === true
    )
  );
}

async function requireAdmin(request) {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Silakan login sebagai admin.");
  }
  if (isAdminRequest(request)) return;
  const snap = await admin.database().ref(`admins/${request.auth.uid}`).get();
  if (snap.val() !== true) {
    throw new HttpsError("permission-denied", "Fitur ini hanya untuk admin.");
  }
}

function projectId() {
  return process.env.GCLOUD_PROJECT || process.env.GCP_PROJECT || admin.app().options.projectId;
}

function maskKey(value) {
  const key = String(value || "");
  return key.length >= 4 ? `••••••••${key.slice(-4)}` : "••••••••";
}

function sanitize(value, apiKey) {
  let text = String(value || "");
  if (apiKey) text = text.split(apiKey).join("[redacted]");
  return text.slice(0, 500);
}

function normalizeModel(value) {
  const model = String(value || DEFAULT_GEMINI_MODEL).trim();
  if (!/^[A-Za-z0-9._-]{2,80}$/.test(model)) {
    throw new HttpsError("invalid-argument", "Nama model Gemini tidak valid.");
  }
  return model;
}

async function geminiCall({ apiKey, model, prompt, systemInstruction, maxOutputTokens = 256 }) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 90000);
  try {
    const payload = {
      model,
      input: prompt,
      generation_config: {
        temperature: 0.85,
        max_output_tokens: Math.max(8, Math.min(Number(maxOutputTokens) || 256, 4096)),
      },
    };
    if (systemInstruction) payload.system_instruction = systemInstruction;
    const response = await fetch("https://generativelanguage.googleapis.com/v1beta/interactions", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "x-goog-api-key": apiKey,
      },
      body: JSON.stringify(payload),
      signal: controller.signal,
    });
    const data = await response.json().catch(() => null);
    if (!response.ok) {
      const message = data && data.error && data.error.message
        ? data.error.message
        : `Gemini HTTP ${response.status}`;
      const error = new Error(sanitize(message, apiKey));
      error.status = response.status;
      throw error;
    }
    if (data && data.status && data.status !== "completed") {
      const error = new Error(`Gemini interaction ${data.status}`);
      error.status = 400;
      throw error;
    }
    const steps = data && Array.isArray(data.steps) ? data.steps : [];
    const text = steps
      .filter((step) => step.type === "model_output")
      .flatMap((step) => (Array.isArray(step.content) ? step.content : []))
      .filter((part) => part.type === "text")
      .map((part) => part.text || "")
      .join("")
      .trim();
    return {
      text,
      tokens: Number(data && data.usage && data.usage.total_tokens) || 0,
    };
  } finally {
    clearTimeout(timer);
  }
}

function geminiStatus(error) {
  const status = error && error.status;
  if (status === 400 || status === 403) return "invalid-key";
  if (status === 429) return "rate-limit";
  if (status === 404) return "model-unavailable";
  return "connection-failed";
}

async function storeGeminiKey(apiKey) {
  const parent = `projects/${projectId()}`;
  const secretName = `${parent}/secrets/${BOT_SECRET_ID}`;
  try {
    await secretManager.createSecret({
      parent,
      secretId: BOT_SECRET_ID,
      secret: { replication: { automatic: {} } },
    });
  } catch (error) {
    if (error.code !== 6) throw error; // 6 = ALREADY_EXISTS
  }
  await secretManager.addSecretVersion({
    parent: secretName,
    payload: { data: Buffer.from(apiKey, "utf8") },
  });
  return secretName;
}

async function databaseGeminiKey() {
  const snap = await admin.database().ref("geminiSettings/current/apiKey").get();
  return String(snap.val() || "").trim();
}

async function hasGeminiKey(secretName) {
  if (secretName) return true;
  return Boolean(await databaseGeminiKey());
}

async function readGeminiKey(secretName) {
  if (secretName) {
    try {
      const [version] = await secretManager.accessSecretVersion({ name: `${secretName}/versions/latest` });
      return version.payload.data.toString("utf8");
    } catch (error) {
      logger.warn("Secret Manager tidak tersedia, memakai API Key database admin.", error.message);
    }
  }
  const key = await databaseGeminiKey();
  if (!key) throw new HttpsError("failed-precondition", "API Key Gemini belum disimpan.");
  return key;
}

async function logAdmin(action, detail, target = "") {
  try {
    await admin.database().ref("adminLogs").push().set({
      action,
      detail,
      target,
      admin: ADMIN_EMAIL,
      at: Date.now(),
    });
  } catch (error) {
    logger.warn("Gagal menulis log admin USER AJAIB", error);
  }
}

async function logBotActivity({ bot, activity, status, result, permissions, tokenUsage = 0, errorMessage = "" }) {
  await admin.database().ref("botActivityLogs").push().set({
    botUserId: bot.id || "",
    botName: bot.name || "",
    activityType: activity,
    activityStatus: status,
    result: sanitize(result, ""),
    permissionSnapshot: permissions,
    tokenUsage,
    errorMessage: sanitize(errorMessage, ""),
    createdAt: Date.now(),
  });
}

async function increment(ref, amount) {
  const result = await ref.transaction((current) => (Number(current) || 0) + amount);
  return Number(result.snapshot.val()) || 0;
}

function pick(list) {
  return list[crypto.randomInt(list.length)];
}

function slug(value) {
  return String(value || "")
    .toLowerCase()
    .normalize("NFKD")
    .replace(/[^a-z0-9]+/g, ".")
    .replace(/^\.+|\.+$/g, "")
    .slice(0, 32) || "bot";
}

function uniqueIdentity({ usedNames, usedUsernames, usedEmails }) {
  for (let attempt = 0; attempt < 500; attempt += 1) {
    const name = `${pick(FIRST_NAMES)} ${pick(LAST_NAMES)}`;
    const base = slug(name);
    const suffix = crypto.randomInt(10, 99);
    const username = `${base}${suffix}`.slice(0, 40);
    const email = `${username}@${BOT_EMAIL_DOMAIN}`;
    const nameKey = name.toLowerCase();
    if (usedNames.has(nameKey) || usedUsernames.has(username) || usedEmails.has(email)) continue;
    usedNames.add(nameKey);
    usedUsernames.add(username);
    usedEmails.add(email);
    return { name, username, email };
  }
  throw new HttpsError("resource-exhausted", "Tidak dapat membuat identitas unik. Coba lagi.");
}

function aiInstruction({ name, personality, style, permissions }) {
  const allowed = ACTIVITY_KEYS.filter((key) => permissions[key]).map((key) => ACTIVITY_LABELS[key]);
  return [
    `Kamu adalah ${name}, akun internal USER AJAIB PoinTask.`,
    `Kepribadian: ${personality}. Gaya bahasa: ${style}.`,
    `Aktivitas yang diizinkan backend: ${allowed.length ? allowed.join(", ") : "tidak ada"}.`,
    "Kamu bukan manusia dan tidak boleh menyamar sebagai pengguna manusia.",
    "Jangan membuat klaim hadiah, uang, referral, transaksi, atau aktivitas manusia yang nyata.",
    "Gunakan data internal dan bantu admin menguji alur aplikasi secara jujur.",
    "Jika aktivitas tidak diizinkan, tolak dengan sopan dan jelaskan bahwa backend membatasinya.",
  ].join(" ");
}

async function validateGeminiKey(apiKey, model) {
  try {
    return await geminiCall({
      apiKey,
      model,
      prompt: "Balas hanya dengan kata: OK",
      maxOutputTokens: 512,
    });
  } catch (error) {
    const status = geminiStatus(error);
    const message = status === "invalid-key"
      ? "API Key Gemini tidak valid."
      : status === "rate-limit"
        ? "Kuota atau rate limit Gemini sedang tercapai."
        : status === "model-unavailable"
          ? "Model Gemini tidak tersedia."
          : "Koneksi ke Gemini gagal.";
    throw new HttpsError("invalid-argument", message);
  }
}

exports.saveGeminiKey = onCall({ timeoutSeconds: 120 }, async (request) => {
  await requireAdmin(request);
  const apiKey = String((request.data && request.data.apiKey) || "").trim();
  const model = normalizeModel(request.data && request.data.model);
  const currentSnap = await admin.database().ref("geminiSettings/current").get();
  const current = currentSnap.val() || {};

  let secretName = current.secretName || "";
  let masked = current.masked || "";
  const hasDatabaseKey = await hasGeminiKey("");
  if (apiKey) {
    if (apiKey.length < 20) {
      throw new HttpsError("invalid-argument", "API Key Gemini terlalu pendek.");
    }
    await validateGeminiKey(apiKey, model);
    secretName = await storeGeminiKey(apiKey);
    masked = maskKey(apiKey);
  } else if (!secretName && !hasDatabaseKey) {
    throw new HttpsError("failed-precondition", "Belum ada API Key Gemini yang tersimpan.");
  }

  const now = Date.now();
  const localMode = !apiKey && !secretName && hasDatabaseKey;
  await admin.database().ref("geminiSettings/current").update({
    secretName,
    masked,
    model,
    localMode,
    ...(apiKey ? { apiKey: null } : {}),
    updatedAt: now,
  });
  await admin.database().ref("botConfig/gemini").update({
    configured: true,
    masked,
    model,
    status: "connected",
    lastTestAt: now,
    lastError: "",
    localMode,
    updatedAt: now,
  });
  await logAdmin("USER AJAIB — API Key Gemini", apiKey ? "API Key Gemini disimpan/diganti." : "Model Gemini diperbarui.");
  return { configured: true, masked, model, status: "connected", localMode };
});

exports.testGeminiConnection = onCall({ timeoutSeconds: 120 }, async (request) => {
  await requireAdmin(request);
  const snap = await admin.database().ref("geminiSettings/current").get();
  const current = snap.val() || {};
  if (!(await hasGeminiKey(current.secretName))) {
    await admin.database().ref("botConfig/gemini").update({
      configured: false,
      status: "no-key",
      lastError: "Belum ada API Key.",
      updatedAt: Date.now(),
    });
    return { ok: false, status: "no-key", message: "Belum ada API Key Gemini." };
  }

  const model = normalizeModel(current.model);
  try {
    const apiKey = await readGeminiKey(current.secretName);
    const result = await geminiCall({
      apiKey,
      model,
      prompt: "Balas hanya dengan kata: OK",
      maxOutputTokens: 512,
    });
    const now = Date.now();
    await admin.database().ref("botConfig/gemini").update({
      configured: true,
      masked: current.masked || maskKey(apiKey),
      model,
      status: "connected",
      lastTestAt: now,
      lastError: "",
      localMode: !current.secretName,
      updatedAt: now,
    });
    return { ok: true, status: "connected", model, message: result.text || "OK", localMode: !current.secretName };
  } catch (error) {
    const status = geminiStatus(error);
    await admin.database().ref("botConfig/gemini").update({
      configured: true,
      status,
      lastError: sanitize(error.message, ""),
      updatedAt: Date.now(),
    });
    return { ok: false, status, message: sanitize(error.message, "") };
  }
});

exports.generateBotUsers = onCall({ timeoutSeconds: 120, memory: "512MiB" }, async (request) => {
  await requireAdmin(request);
  const count = Number(request.data && request.data.count);
  const vipLevel = Number(request.data && request.data.vipLevel);
  if (!Number.isInteger(count) || count < 1 || count > 100) {
    throw new HttpsError("invalid-argument", "Jumlah akun harus 1 sampai 100.");
  }
  if (!Number.isInteger(vipLevel) || vipLevel < 1 || vipLevel > 5) {
    throw new HttpsError("invalid-argument", "Level VIP harus 1 sampai 5.");
  }

  const [botsSnap, globalSnap] = await Promise.all([
    admin.database().ref("botUsers").get(),
    admin.database().ref("botGlobalPermissions").get(),
  ]);
  const global = { ...DEFAULT_PERMISSIONS, ...(globalSnap.val() || {}) };
  const usedNames = new Set();
  const usedUsernames = new Set();
  const usedEmails = new Set();
  botsSnap.forEach((child) => {
    const value = child.val() || {};
    if (value.name) usedNames.add(String(value.name).toLowerCase());
    if (value.username) usedUsernames.add(String(value.username));
    if (value.email) usedEmails.add(String(value.email));
  });

  const now = Date.now();
  const updates = {};
  const ids = [];
  for (let index = 0; index < count; index += 1) {
    const identity = uniqueIdentity({ usedNames, usedUsernames, usedEmails });
    const personality = pick(PERSONALITIES);
    const style = pick(LANGUAGE_STYLES);
    const characterName = `${pick(FIRST_NAMES)} ${pick(LAST_NAMES)}`;
    const botId = admin.database().ref("botUsers").push().key;
    ids.push(botId);
    updates[`botUsers/${botId}`] = {
      id: botId,
      name: identity.name,
      username: identity.username,
      email: identity.email,
      avatar: "bot",
      bio: "Akun internal USER AJAIB untuk pengujian fitur PoinTask.",
      vipLevel,
      characterName,
      aiPersonality: personality,
      aiInstruction: aiInstruction({ name: identity.name, personality, style, permissions: global }),
      languageStyle: style,
      activityLevel: pick(["rendah", "sedang", "tinggi"]),
      topics: pick(TOPICS),
      responseStyle: pick(RESPONSE_STYLES),
      accountStatus: "active",
      activityStatus: "idle",
      isBot: true,
      createdAt: now + index,
      updatedAt: now + index,
      lastActiveAt: 0,
      activityCount: 0,
      totalRequests: 0,
      totalTokens: 0,
    };
    updates[`botActivityPermissions/${botId}`] = {
      botUserId: botId,
      ...global,
      updatedAt: now,
    };
  }

  await admin.database().ref().update(updates);
  await logAdmin("USER AJAIB — Generate", `${count} akun dibuat (VIP ${vipLevel}).`);
  return { created: count, failed: 0, ids };
});

function activityPrompt(activity, bot) {
  const common = `Kamu adalah ${bot.characterName || bot.name}, bot internal PoinTask. Kepribadian: ${bot.aiPersonality || "ramah"}. Gaya bahasa: ${bot.languageStyle || "sopan"}.`;
  const prompts = {
    checkin: "Buat catatan singkat untuk simulasi check-in internal. Sebutkan bahwa ini hanya pengujian internal dan tidak menghasilkan hadiah nyata.",
    task: "Buat rencana singkat untuk menguji alur halaman tugas internal. Jangan mengklaim menyelesaikan tugas berhadiah atau mendapatkan poin nyata.",
    bonus: "Jelaskan hasil pengujian tampilan halaman bonus internal. Jangan mengklaim bonus nyata.",
    exchangePoints: "Buat catatan simulasi alur tukar poin internal. Tegaskan tidak ada penukaran uang atau aset nyata.",
    editProfile: "Buat saran pembaruan profil internal yang aman dan tidak menyinggung data pengguna manusia.",
    referral: "Buat catatan simulasi alur referral internal. Tegaskan tidak ada referral atau bonus nyata.",
  };
  return `${common}\n\n${prompts[activity]}\nJawab dalam Bahasa Indonesia, maksimal 3 kalimat.`;
}

exports.runBotActivity = onCall({ timeoutSeconds: 120, memory: "256MiB" }, async (request) => {
  await requireAdmin(request);
  const botId = String((request.data && request.data.botId) || "").trim();
  const activity = String((request.data && request.data.activity) || "").trim();
  if (!botId) throw new HttpsError("invalid-argument", "Bot tidak valid.");
  if (!ACTIVITY_KEYS.includes(activity)) throw new HttpsError("invalid-argument", "Aktivitas tidak dikenal.");

  const [botSnap, globalSnap, permissionSnap, settingsSnap, geminiSnap] = await Promise.all([
    admin.database().ref(`botUsers/${botId}`).get(),
    admin.database().ref("botGlobalPermissions").get(),
    admin.database().ref(`botActivityPermissions/${botId}`).get(),
    admin.database().ref("botSettings").get(),
    admin.database().ref("geminiSettings/current").get(),
  ]);
  const bot = botSnap.val();
  if (!bot) throw new HttpsError("not-found", "Akun bot tidak ditemukan.");
  const global = { ...DEFAULT_PERMISSIONS, ...(globalSnap.val() || {}) };
  const botPermissions = permissionSnap.exists()
    ? { ...DEFAULT_PERMISSIONS, ...(permissionSnap.val() || {}) }
    : { ...global };
  const effective = {};
  for (const key of ACTIVITY_KEYS) effective[key] = global[key] === true && botPermissions[key] === true;
  const settings = { ...DEFAULT_BOT_SETTINGS, ...(settingsSnap.val() || {}) };
  const gemini = geminiSnap.val() || {};

  if (bot.accountStatus !== "active") {
    await logBotActivity({ bot, activity, status: "denied", result: "", permissions: effective, errorMessage: "Akun nonaktif." });
    throw new HttpsError("failed-precondition", "Akun bot sedang nonaktif.");
  }
  if (bot.activityStatus === "paused") {
    await logBotActivity({ bot, activity, status: "denied", result: "", permissions: effective, errorMessage: "Aktivitas dijeda." });
    throw new HttpsError("failed-precondition", "Aktivitas bot sedang dijeda.");
  }
  if (!effective[activity]) {
    await logBotActivity({ bot, activity, status: "denied", result: "", permissions: effective, errorMessage: "Izin aktivitas ditolak backend." });
    throw new HttpsError("permission-denied", "Aktivitas ini tidak diizinkan oleh pengaturan global/per akun.");
  }
  if (settings.stopped) {
    throw new HttpsError("failed-precondition", "Seluruh aktivitas AI sedang dihentikan admin.");
  }
  if (!(await hasGeminiKey(gemini.secretName))) {
    throw new HttpsError("failed-precondition", "API Key Gemini belum disimpan.");
  }

  const now = Date.now();
  const today = wibDate(now);
  const minuteKey = new Date(now).toISOString().slice(0, 16);
  const perMinute = await increment(admin.database().ref(`botRateLimits/${minuteKey}`), 1);
  if (perMinute > Number(settings.requestsPerMinute || DEFAULT_BOT_SETTINGS.requestsPerMinute)) {
    await increment(admin.database().ref(`botRateLimits/${minuteKey}`), -1);
    throw new HttpsError("resource-exhausted", "Batas request Gemini per menit tercapai.");
  }
  const perDay = await increment(admin.database().ref(`botUsageGlobal/${today}/requestCount`), 1);
  if (perDay > Number(settings.requestsPerDay || DEFAULT_BOT_SETTINGS.requestsPerDay)) {
    await increment(admin.database().ref(`botUsageGlobal/${today}/requestCount`), -1);
    throw new HttpsError("resource-exhausted", "Batas request Gemini per hari tercapai.");
  }
  const botDaily = await increment(admin.database().ref(`botUsage/${botId}/${today}/requestCount`), 1);

  await admin.database().ref(`botUsers/${botId}`).update({
    activityStatus: "active",
    updatedAt: now,
  });

  try {
    const apiKey = await readGeminiKey(gemini.secretName);
    const model = normalizeModel(gemini.model);
    const result = await geminiCall({
      apiKey,
      model,
      prompt: activityPrompt(activity, bot),
      systemInstruction: bot.aiInstruction,
      maxOutputTokens: settings.maxTokensPerRequest,
    });
    await increment(admin.database().ref(`botUsage/${botId}/${today}/tokenUsage`), result.tokens);
    await increment(admin.database().ref(`botUsageGlobal/${today}/tokenUsage`), result.tokens);
    await increment(admin.database().ref("botConfig/gemini/totalRequests"), 1);
    await increment(admin.database().ref("botConfig/gemini/totalTokens"), result.tokens);
    await admin.database().ref(`botUsers/${botId}`).transaction((current) => {
      if (!current) return current;
      current.activityStatus = "idle";
      current.lastActiveAt = now;
      current.updatedAt = now;
      current.activityCount = (Number(current.activityCount) || 0) + 1;
      current.totalRequests = (Number(current.totalRequests) || 0) + 1;
      current.totalTokens = (Number(current.totalTokens) || 0) + result.tokens;
      return current;
    });
    await logBotActivity({
      bot,
      activity,
      status: "success",
      result: result.text,
      permissions: effective,
      tokenUsage: result.tokens,
    });
    return {
      ok: true,
      activity,
      message: result.text,
      tokens: result.tokens,
      perMinute,
      perDay,
      botDaily,
    };
  } catch (error) {
    await admin.database().ref(`botUsers/${botId}`).update({
      activityStatus: "error",
      updatedAt: Date.now(),
    });
    await logBotActivity({
      bot,
      activity,
      status: "error",
      result: "",
      permissions: effective,
      errorMessage: error.message,
    });
    throw new HttpsError("internal", sanitize(error.message, ""));
  }
});
