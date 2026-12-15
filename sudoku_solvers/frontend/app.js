const gridEl = document.getElementById("grid");
const statusEl = document.getElementById("statusBanner");
const stepsEl = document.getElementById("stepsVal");
const timeEl = document.getElementById("timeVal");
const emptyEl = document.getElementById("emptyVal");

const inputs = [];
let clueMask = Array.from({ length: 9 }, () => Array(9).fill(false));

function buildGrid() {
  gridEl.innerHTML = "";
  for (let r = 0; r < 9; r++) {
    const rowInputs = [];
    for (let c = 0; c < 9; c++) {
      const inp = document.createElement("input");
      inp.type = "text";
      inp.maxLength = 1;
      inp.inputMode = "numeric";
      inp.className = "cell";
      inp.dataset.r = r;
      inp.dataset.c = c;

      inp.addEventListener("input", () => {
        const cleaned = inp.value.replace(/[^1-9]/g, "");
        inp.value = cleaned;
        clueMask[r][c] = cleaned !== "";
        inp.classList.remove("solved-cell");
        inp.classList.toggle("clue", clueMask[r][c]);
        updateEmptyCount();
      });

      inp.addEventListener("keydown", (e) => {
        if (e.key === "Backspace" || e.key === "Delete" || e.key === "0") {
          inp.value = "";
          clueMask[r][c] = false;
          inp.classList.remove("clue", "solved-cell");
          updateEmptyCount();
          return;
        }
        const dir = {
          ArrowUp: [-1, 0],
          ArrowDown: [1, 0],
          ArrowLeft: [0, -1],
          ArrowRight: [0, 1],
        }[e.key];
        if (dir) {
          e.preventDefault();
          const nr = (r + dir[0] + 9) % 9;
          const nc = (c + dir[1] + 9) % 9;
          inputs[nr][nc].focus();
        }
      });

      rowInputs.push(inp);
      gridEl.appendChild(inp);
    }
    inputs.push(rowInputs);
  }
}

function readBoard() {
  const board = [];
  for (let r = 0; r < 9; r++) {
    const row = [];
    for (let c = 0; c < 9; c++) {
      const v = parseInt(inputs[r][c].value, 10);
      row.push(Number.isInteger(v) && v >= 1 && v <= 9 ? v : 0);
    }
    board.push(row);
  }
  return board;
}

function renderBoard(board, markSolvedCells = false) {
  for (let r = 0; r < 9; r++) {
    for (let c = 0; c < 9; c++) {
      const val = board[r][c];
      const inp = inputs[r][c];
      inp.value = val === 0 ? "" : String(val);
      inp.classList.remove("clue", "solved-cell");
      if (clueMask[r][c]) {
        inp.classList.add("clue");
      } else if (markSolvedCells && val !== 0) {
        inp.classList.add("solved-cell");
      }
    }
  }
  updateEmptyCount();
}

function updateEmptyCount() {
  const board = readBoard();
  let empty = 0;
  for (let r = 0; r < 9; r++) {
    for (let c = 0; c < 9; c++) {
      if (board[r][c] === 0) empty++;
    }
  }
  emptyEl.textContent = String(empty);
}

function setStatus(msg, mode = "") {
  statusEl.textContent = msg;
  statusEl.className = "status-banner" + (mode ? ` ${mode}` : "");
}

async function loadSample() {
  const res = await fetch("/api/sample");
  const data = await res.json();
  clueMask = Array.from({ length: 9 }, (_, r) =>
    Array.from({ length: 9 }, (_, c) => data.board[r][c] !== 0)
  );
  renderBoard(data.board, false);
  stepsEl.textContent = "0";
  timeEl.textContent = "0 µs";
  setStatus("Loaded classic 9x9 sample puzzle.", "ok");
}

async function validateBoard() {
  const board = readBoard();
  const res = await fetch("/api/validate", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ board }),
  });
  const data = await res.json();
  setStatus(data.message, data.valid ? "ok" : "err");
}

async function solveBoard() {
  const board = readBoard();
  clueMask = Array.from({ length: 9 }, (_, r) =>
    Array.from({ length: 9 }, (_, c) => board[r][c] !== 0)
  );
  const res = await fetch("/api/solve", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ board }),
  });
  const data = await res.json();
  stepsEl.textContent = String(data.steps ?? 0);
  timeEl.textContent = `${data.elapsedMicros ?? 0} µs`;

  if (data.solvable) {
    renderBoard(data.board, true);
    setStatus(data.message, "ok");
  } else {
    setStatus(data.message || "Could not solve board.", "err");
  }
}

function clearBoard() {
  clueMask = Array.from({ length: 9 }, () => Array(9).fill(false));
  renderBoard(Array.from({ length: 9 }, () => Array(9).fill(0)), false);
  stepsEl.textContent = "0";
  timeEl.textContent = "0 µs";
  setStatus("Cleared board.");
}

document.getElementById("solveBtn").addEventListener("click", solveBoard);
document.getElementById("validateBtn").addEventListener("click", validateBoard);
document.getElementById("sampleBtn").addEventListener("click", loadSample);
document.getElementById("clearBtn").addEventListener("click", clearBoard);

buildGrid();
loadSample();
