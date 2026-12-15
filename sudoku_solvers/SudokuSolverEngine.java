import java.util.ArrayList;
import java.util.List;

/**
 * DSA-driven 9x9 Sudoku Solver Engine in Java.
 *
 * Algorithms & Data Structures:
 * 1. Bitmasking (int[9] rowMask, colMask, boxMask):
 *    - Bits 1..9 represent digits 1..9 in a single int.
 *    - Checking if digit d is valid in (r, c), placing d, or removing d takes O(1) time.
 * 2. Backtracking with MRV (Minimum Remaining Values) Heuristic:
 *    - At each search step, selects the empty cell with the fewest valid candidates (0..9)
 *      instead of scanning left-to-right blindly, drastically pruning the search tree.
 * 3. Board Validation:
 *    - Verifies initial clues have no duplicate digits in any row, column, or 3x3 box.
 */
public class SudokuSolverEngine {

    public static final int SIZE = 9;
    private static final int FULL_MASK = 0b1111111110; // bits 1..9 set

    public static class SolveResult {
        public final boolean solvable;
        public final boolean validInput;
        public final int[][] board;
        public final int steps;
        public final long elapsedMicros;
        public final String message;

        public SolveResult(boolean solvable, boolean validInput, int[][] board,
                           int steps, long elapsedMicros, String message) {
            this.solvable = solvable;
            this.validInput = validInput;
            this.board = board;
            this.steps = steps;
            this.elapsedMicros = elapsedMicros;
            this.message = message;
        }
    }

    private int stepCount;

    public boolean isBoardValid(int[][] board) {
        if (board == null || board.length != SIZE) return false;
        int[] rows = new int[SIZE];
        int[] cols = new int[SIZE];
        int[] boxes = new int[SIZE];

        for (int r = 0; r < SIZE; r++) {
            if (board[r] == null || board[r].length != SIZE) return false;
            for (int c = 0; c < SIZE; c++) {
                int val = board[r][c];
                if (val == 0) continue;
                if (val < 1 || val > 9) return false;

                int bit = 1 << val;
                int b = boxIndex(r, c);
                if ((rows[r] & bit) != 0 || (cols[c] & bit) != 0 || (boxes[b] & bit) != 0) {
                    return false;
                }
                rows[r] |= bit;
                cols[c] |= bit;
                boxes[b] |= bit;
            }
        }
        return true;
    }

    public SolveResult solve(int[][] initialBoard) {
        long startNs = System.nanoTime();
        stepCount = 0;

        int[][] grid = copyBoard(initialBoard);
        if (!isBoardValid(grid)) {
            long elapsed = (System.nanoTime() - startNs) / 1_000L;
            return new SolveResult(false, false, grid, 0, elapsed,
                "Invalid board: duplicate digit in a row, column, or 3x3 box.");
        }

        int[] rowMask = new int[SIZE];
        int[] colMask = new int[SIZE];
        int[] boxMask = new int[SIZE];

        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                int val = grid[r][c];
                if (val != 0) {
                    int bit = 1 << val;
                    rowMask[r] |= bit;
                    colMask[c] |= bit;
                    boxMask[boxIndex(r, c)] |= bit;
                }
            }
        }

        boolean found = backtrackMRV(grid, rowMask, colMask, boxMask);
        long elapsed = (System.nanoTime() - startNs) / 1_000L;

        if (found) {
            return new SolveResult(true, true, grid, stepCount, elapsed,
                "Solved using bitmasking + MRV backtracking.");
        }
        return new SolveResult(false, true, grid, stepCount, elapsed,
            "No valid solution exists for this puzzle.");
    }

    private boolean backtrackMRV(int[][] grid, int[] rowMask, int[] colMask, int[] boxMask) {
        int bestR = -1;
        int bestC = -1;
        int bestCandidatesMask = 0;
        int minOptions = 10;

        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                if (grid[r][c] == 0) {
                    int used = rowMask[r] | colMask[c] | boxMask[boxIndex(r, c)];
                    int available = (~used) & FULL_MASK;
                    int count = Integer.bitCount(available);

                    if (count == 0) {
                        return false;
                    }
                    if (count < minOptions) {
                        minOptions = count;
                        bestR = r;
                        bestC = c;
                        bestCandidatesMask = available;
                        if (count == 1) {
                            break;
                        }
                    }
                }
            }
            if (minOptions == 1) {
                break;
            }
        }

        if (bestR == -1) {
            return true;
        }

        int b = boxIndex(bestR, bestC);
        int mask = bestCandidatesMask;

        while (mask != 0) {
            int lsb = mask & -mask;
            int digit = Integer.numberOfTrailingZeros(lsb);
            mask ^= lsb;

            stepCount++;
            grid[bestR][bestC] = digit;
            rowMask[bestR] |= lsb;
            colMask[bestC] |= lsb;
            boxMask[b] |= lsb;

            if (backtrackMRV(grid, rowMask, colMask, boxMask)) {
                return true;
            }

            grid[bestR][bestC] = 0;
            rowMask[bestR] ^= lsb;
            colMask[bestC] ^= lsb;
            boxMask[b] ^= lsb;
        }

        return false;
    }

    public int[][] samplePuzzle() {
        return new int[][] {
            {5, 3, 0, 0, 7, 0, 0, 0, 0},
            {6, 0, 0, 1, 9, 5, 0, 0, 0},
            {0, 9, 8, 0, 0, 0, 0, 6, 0},
            {8, 0, 0, 0, 6, 0, 0, 0, 3},
            {4, 0, 0, 8, 0, 3, 0, 0, 1},
            {7, 0, 0, 0, 2, 0, 0, 0, 6},
            {0, 6, 0, 0, 0, 0, 2, 8, 0},
            {0, 0, 0, 4, 1, 9, 0, 0, 5},
            {0, 0, 0, 0, 8, 0, 0, 7, 9}
        };
    }

    private static int boxIndex(int r, int c) {
        return (r / 3) * 3 + (c / 3);
    }

    private static int[][] copyBoard(int[][] src) {
        int[][] copy = new int[SIZE][SIZE];
        for (int r = 0; r < SIZE; r++) {
            System.arraycopy(src[r], 0, copy[r], 0, SIZE);
        }
        return copy;
    }

    public static String boardToJson(int[][] board) {
        StringBuilder sb = new StringBuilder("[");
        for (int r = 0; r < SIZE; r++) {
            if (r > 0) sb.append(",");
            sb.append("[");
            for (int c = 0; c < SIZE; c++) {
                if (c > 0) sb.append(",");
                sb.append(board[r][c]);
            }
            sb.append("]");
        }
        sb.append("]");
        return sb.toString();
    }

    public static String resultToJson(SolveResult res) {
        return "{"
            + "\"solvable\":" + res.solvable + ","
            + "\"validInput\":" + res.validInput + ","
            + "\"steps\":" + res.steps + ","
            + "\"elapsedMicros\":" + res.elapsedMicros + ","
            + "\"message\":\"" + escapeJson(res.message) + "\","
            + "\"board\":" + boardToJson(res.board)
            + "}";
    }

    private static String escapeJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public static int[][] parseBoardFromJson(String body) {
        int boardKey = body.indexOf("board");
        if (boardKey == -1) return null;
        int firstBracket = body.indexOf('[', boardKey);
        int lastBracket = body.lastIndexOf(']');
        if (firstBracket == -1 || lastBracket == -1 || lastBracket <= firstBracket) return null;

        String inner = body.substring(firstBracket + 1, lastBracket).trim();
        List<int[]> rows = new ArrayList<>();

        int depth = 0;
        int rowStart = -1;
        for (int i = 0; i < inner.length(); i++) {
            char ch = inner.charAt(i);
            if (ch == '[') {
                if (depth == 0) rowStart = i + 1;
                depth++;
            } else if (ch == ']') {
                depth--;
                if (depth == 0 && rowStart != -1) {
                    String rowStr = inner.substring(rowStart, i);
                    String[] parts = rowStr.split(",");
                    if (parts.length != SIZE) return null;
                    int[] row = new int[SIZE];
                    for (int c = 0; c < SIZE; c++) {
                        String tok = parts[c].trim();
                        if (tok.isEmpty()) return null;
                        row[c] = Integer.parseInt(tok);
                    }
                    rows.add(row);
                    rowStart = -1;
                }
            }
        }

        if (rows.size() != SIZE) return null;
        return rows.toArray(new int[SIZE][SIZE]);
    }
}
