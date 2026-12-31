const crypto = require("crypto");
const admin = require("firebase-admin");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { logger } = require("firebase-functions");

admin.initializeApp();

const WIB_OFFSET_MS = 7 * 60 * 60 * 1000;
// Urutan mengikuti posisi sektor pada gambar roda, mulai dari sektor paling atas lalu searah jarum jam.
const PRIZES = [
  { index: 0, prize: 10, tier: "small" },
  { index: 1, prize: 0, tier: "small" },
  { index: 2, prize: 20, tier: "small" },
  { index: 3, prize: 30, tier: "big" },
  { index: 4, prize: 0, tier: "small" },
  { index: 5, prize: 40, tier: "big" },
  { index: 6, prize: 50, tier: "big" },
  { index: 7, prize: 0, tier: "small" },
];
const SMALL = PRIZES.filter((p) => p.tier === "small");
const BIG = PRIZES.filter((p) => p.tier === "big");

function wibDate(now) {
  return new Date(now + WIB_OFFSET_MS).toISOString().slice(0, 10);
}

function pickPrize() {
  const pool = crypto.randomInt(100) < 70 ? SMALL : BIG;
  return pool[crypto.randomInt(pool.length)];
}

const DAILY_CHANCES = 5;

function chanceCount(spin, date) {
  if (!spin || spin.day !== date) return DAILY_CHANCES;
  const value = Number(spin.chances);
  return Number.isFinite(value) && value >= 0
    ? Math.min(value, DAILY_CHANCES)
    : DAILY_CHANCES;
}

exports.spinWheel = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Silakan login terlebih dahulu.");
  }

  const uid = request.auth.uid;
  const now = Date.now();
  const date = wibDate(now);
  const userRef = admin.database().ref(`users/${uid}`);
  let outcome = null;
  let noChance = false;
  let notReady = false;

  const { committed } = await userRef.transaction((current) => {
    if (!current || !current.rewards || typeof current.rewards.points !== "number") {
      notReady = true;
      return;
    }
    const spin = current.spin && typeof current.spin === "object" ? current.spin : {};
    const chances = chanceCount(spin, date);
    if (chances < 1) {
      noChance = true;
      return;
    }

    const sector = pickPrize();
    const points = current.rewards.points + sector.prize;
    const history = spin.history && typeof spin.history === "object" ? spin.history : {};
    const count = spin.day === date ? Number(spin.count) || 0 : 0;

    current.rewards.points = points;
    current.spin = {
      day: date,
      count: count + 1,
      chances: chances - 1,
      rewardedCount: spin.day === date ? Number(spin.rewardedCount) || 0 : 0,
      lastRewardAt: spin.day === date ? Number(spin.lastRewardAt) || 0 : 0,
      lastPrize: sector.prize,
      lastIndex: sector.index,
      lastAt: now,
      history,
    };
    current.spin.history[String(now)] = {
      date,
      index: sector.index,
      prize: sector.prize,
      at: now,
    };

    outcome = {
      index: sector.index,
      prize: sector.prize,
      points,
      date,
      at: now,
      chances: chances - 1,
    };
    return current;
  });

  if (!committed) {
    if (noChance) {
      throw new HttpsError("resource-exhausted", "Kesempatan spin habis. Tonton video untuk +1.");
    }
    if (notReady) {
      throw new HttpsError("failed-precondition", "Data poin belum siap. Coba lagi.");
    }
    throw new HttpsError("aborted", "Spin gagal diproses. Coba lagi.");
  }

  if (!outcome) {
    throw new HttpsError("internal", "Hasil spin tidak tersedia.");
  }

  try {
    await admin.database().ref(`users/${uid}/transactions/spin-${now}`).set({
      type: "spin",
      points: outcome.prize,
      day: date,
      at: admin.database.ServerValue.TIMESTAMP,
      index: outcome.index,
    });
  } catch (error) {
    logger.warn("Gagal menulis riwayat transaksi spin", error);
  }

  return outcome;
});

exports.grantSpinChance = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Silakan login terlebih dahulu.");
  }

  const uid = request.auth.uid;
  const now = Date.now();
  const date = wibDate(now);
  const userRef = admin.database().ref(`users/${uid}`);
  let chances = null;
  let notReady = false;

  const { committed } = await userRef.transaction((current) => {
    if (!current || !current.rewards || typeof current.rewards.points !== "number") {
      notReady = true;
      return;
    }
    const spin = current.spin && typeof current.spin === "object" ? current.spin : {};
    const next = Math.min(chanceCount(spin, date) + 1, DAILY_CHANCES);
    const rewardedCount = spin.day === date ? Number(spin.rewardedCount) || 0 : 0;
    current.spin = {
      ...spin,
      day: date,
      count: spin.day === date ? Number(spin.count) || 0 : 0,
      chances: next,
      rewardedCount: rewardedCount + 1,
      lastRewardAt: now,
    };
    chances = next;
    return current;
  });

  if (!committed) {
    if (notReady) {
      throw new HttpsError("failed-precondition", "Data pengguna belum siap. Coba lagi.");
    }
    throw new HttpsError("aborted", "Kesempatan tambahan gagal diproses. Coba lagi.");
  }

  return { chances };
});

Object.assign(exports, require("./bots"));
