const crypto = require("crypto");
const admin = require("firebase-admin");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { logger } = require("firebase-functions");

admin.initializeApp();

const WIB_OFFSET_MS = 7 * 60 * 60 * 1000;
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

exports.spinWheel = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Silakan login terlebih dahulu.");
  }

  const uid = request.auth.uid;
  const now = Date.now();
  const date = wibDate(now);
  const rewardsRef = admin.database().ref(`users/${uid}/rewards`);
  let outcome = null;
  let alreadySpun = false;
  let notReady = false;

  const { committed } = await rewardsRef.transaction((current) => {
    if (!current) {
      notReady = true;
      return;
    }
    if (current.spinDay === date) {
      alreadySpun = true;
      return;
    }
    if (typeof current.points !== "number") {
      notReady = true;
      return;
    }

    const sector = pickPrize();
    const points = current.points + sector.prize;
    const history = current.spinHistory && typeof current.spinHistory === "object"
      ? current.spinHistory
      : {};

    current.points = points;
    current.spinDay = date;
    current.spinCount = (Number(current.spinCount) || 0) + 1;
    current.lastSpinPrize = sector.prize;
    current.lastSpinIndex = sector.index;
    current.lastSpinAt = now;
    current.spinHistory = history;
    current.spinHistory[date] = { index: sector.index, prize: sector.prize, at: now };

    outcome = {
      index: sector.index,
      prize: sector.prize,
      points,
      date,
      at: now,
    };
    return current;
  });

  if (!committed) {
    if (alreadySpun) {
      throw new HttpsError("already-exists", "Spin hari ini sudah digunakan. Kembali besok.");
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
    await admin.database().ref(`users/${uid}/transactions/spin-${date}`).set({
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
