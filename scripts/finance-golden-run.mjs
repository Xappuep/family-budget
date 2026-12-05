#!/usr/bin/env node
/**
 * Stage 10.3 golden adapter — loads PWA calc modules via vm (like tests/calculations.test.js).
 * Does NOT modify production PWA files. Writes docs/android/golden/js-expected-103.json.
 */
"use strict";

import fs from "node:fs";
import path from "node:path";
import vm from "node:vm";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(__dirname, "..");

const FIXTURES = {
  A: {
    id: "A",
    file: "docs/android/synth-fixtures/SYNTH_budget_basic_v2_for_103.json",
    asOfDates: ["2026-11-01", "2026-12-05", "2027-01-01"],
  },
  B: {
    id: "B",
    file: "docs/android/synth-fixtures/SYNTH_extended_v2_for_1029.json",
    asOfDates: ["2026-11-01", "2026-12-05", "2027-01-01"],
  },
  C: {
    id: "C",
    file: "docs/android/synth-fixtures/SYNTH_calc_edge_v2_for_103.json",
    asOfDates: ["2026-11-01", "2026-12-05", "2027-01-01"],
  },
};

const OUT = path.join(ROOT, "docs/android/golden/js-expected-103.json");

function createHarness() {
  const context = {
    console,
    Date,
    Math,
    Number,
    JSON,
    Map,
    Set,
    Object,
    Array,
    String,
    Boolean,
    parseInt,
    parseFloat,
    isNaN,
    Infinity,
    state: {
      accounts: [],
      transactions: [],
      transfers: [],
      goals: [],
      contributions: [],
    },
  };
  vm.createContext(context);
  for (const file of ["constants.js", "money.js", "dates.js", "calculations.js"]) {
    const source = fs.readFileSync(path.join(ROOT, file), "utf8");
    vm.runInContext(source, context);
  }
  vm.runInContext(
    `this.formulas = {
      normalizeGoal,
      calculateDeposit,
      calculateCreditSchedule,
      getGoalCurrentAmount,
      getAccountBalance,
      getAvailableAccountBalanceForContribution,
      calculateSummary,
      calculateCategoryTotals,
      getCreditPaymentDates
    };`,
    context,
  );
  return context;
}

function plain(value) {
  return JSON.parse(JSON.stringify(value));
}

function monthRangeFor(asOf) {
  const [y, m] = asOf.split("-").map(Number);
  const lastDay = new Date(Date.UTC(y, m, 0)).getUTCDate();
  const mm = String(m).padStart(2, "0");
  return {
    from: `${y}-${mm}-01`,
    to: `${y}-${mm}-${String(lastDay).padStart(2, "0")}`,
  };
}

function loadFixtureInto(harness, fixturePath) {
  const raw = JSON.parse(fs.readFileSync(path.join(ROOT, fixturePath), "utf8"));
  const data = raw.data;
  harness.state.accounts = structuredClone(data.accounts || []);
  harness.state.transactions = structuredClone(data.transactions || []);
  harness.state.transfers = structuredClone(data.transfers || []);
  harness.state.goals = structuredClone(data.goals || []);
  harness.state.contributions = structuredClone(data.contributions || []);
  return raw;
}

function setAsOf(harness, asOf) {
  // PWA quirk: getGoalCurrentAmount / calculateSummary savings / normalizeGoal use live today.
  // Override so golden uses explicit asOf (Kotlin contract).
  vm.runInContext(
    `getLocalDateString = function(date) {
      if (arguments.length === 0 || date === undefined) return ${JSON.stringify(asOf)};
      const d = date instanceof Date ? date : new Date(date);
      const y = d.getFullYear();
      const m = String(d.getMonth() + 1).padStart(2, "0");
      const day = String(d.getDate()).padStart(2, "0");
      return y + "-" + m + "-" + day;
    };`,
    harness,
  );
}

function computeSlice(harness, asOf) {
  setAsOf(harness, asOf);
  const api = harness.formulas;

  // Normalize goals with overridden today=asOf (matches Kotlin GoalNormalizer).
  harness.state.goals = harness.state.goals.map((g) => api.normalizeGoal(g));

  const accountBalances = {};
  for (const account of harness.state.accounts) {
    accountBalances[account.id] = api.getAccountBalance(account.id);
  }

  const summaryAll = plain(api.calculateSummary(null));
  const month = monthRangeFor(asOf);
  const summaryMonth = plain(api.calculateSummary(month));

  const categoryExpense = plain(api.calculateCategoryTotals("expense", null));
  const categoryIncome = plain(api.calculateCategoryTotals("income", null));
  const categoryExpenseMonth = plain(api.calculateCategoryTotals("expense", month));
  const categoryIncomeMonth = plain(api.calculateCategoryTotals("income", month));

  const deposits = {};
  const credits = {};
  const creditSchedules = {};
  const goalCurrentAmounts = {};

  for (const goal of harness.state.goals) {
    goalCurrentAmounts[goal.id] = api.getGoalCurrentAmount(goal);
    if (goal.type === "deposit") {
      deposits[goal.id] = plain(api.calculateDeposit(goal, asOf));
    } else if (goal.type === "credit") {
      credits[goal.id] = {
        currentAmount: api.getGoalCurrentAmount(goal),
      };
      creditSchedules[goal.id] = plain(api.calculateCreditSchedule(goal, asOf));
    }
  }

  return {
    asOf,
    monthRange: month,
    accountBalances,
    summaryAll,
    summaryMonth,
    categoryExpense,
    categoryIncome,
    categoryExpenseMonth,
    categoryIncomeMonth,
    deposits,
    credits,
    creditSchedules,
    goalCurrentAmounts,
  };
}

function run() {
  const results = {};
  const fixtureMeta = {};

  for (const key of ["A", "B", "C"]) {
    const spec = FIXTURES[key];
    const harness = createHarness();
    const raw = loadFixtureInto(harness, spec.file);
    // Keep a pristine clone of arrays for each asOf (normalizeGoal mutates goals in place via replace).
    const pristine = {
      accounts: structuredClone(harness.state.accounts),
      transactions: structuredClone(harness.state.transactions),
      transfers: structuredClone(harness.state.transfers),
      goals: structuredClone(harness.state.goals),
      contributions: structuredClone(harness.state.contributions),
    };

    fixtureMeta[key] = {
      id: key,
      file: spec.file.replace(/\\/g, "/"),
      accounts: pristine.accounts.length,
      transactions: pristine.transactions.length,
      transfers: pristine.transfers.length,
      goals: pristine.goals.length,
      contributions: pristine.contributions.length,
      schemaVersion: raw.data?.schemaVersion ?? null,
    };

    results[key] = {};
    for (const asOf of spec.asOfDates) {
      harness.state.accounts = structuredClone(pristine.accounts);
      harness.state.transactions = structuredClone(pristine.transactions);
      harness.state.transfers = structuredClone(pristine.transfers);
      harness.state.goals = structuredClone(pristine.goals);
      harness.state.contributions = structuredClone(pristine.contributions);
      results[key][asOf] = computeSlice(harness, asOf);
    }
  }

  const payload = {
    meta: {
      stage: "10.3",
      generatedBy: "scripts/finance-golden-run.mjs",
      note: "Amounts are integer kopecks. asOf overrides PWA getLocalDateString for savings/normalize.",
      fixtures: fixtureMeta,
      asOfDates: ["2026-11-01", "2026-12-05", "2027-01-01"],
    },
    results,
  };

  fs.mkdirSync(path.dirname(OUT), { recursive: true });
  fs.writeFileSync(OUT, JSON.stringify(payload, null, 2) + "\n", "utf8");
  console.log(`Wrote ${OUT}`);
  for (const key of ["A", "B", "C"]) {
    const dates = Object.keys(results[key]);
    console.log(
      `  Fixture ${key}: ${dates.length} asOf × balances/summary/categories/deposits/credits`,
    );
  }
}

run();
