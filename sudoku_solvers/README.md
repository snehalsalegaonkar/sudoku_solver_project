# DSA Sudoku Solver (Java Backend + Web Frontend)

## What Was Fixed in v2
- Replaced `InputStream.readAllBytes()` (which is Java 9+) with a Java 8+ compatible stream reader so it compiles cleanly on older JDK versions as well.
- Added automatic port fallback (`8080`, `8081`, `8082`, `9000`, or any free port) so it won't fail with `Address already in use` if port `8080` is occupied.

## How to Run
1. Extract this ZIP folder.
2. Double-click `run.bat` on Windows, **or** run in PowerShell/Terminal:
   ```powershell
   javac SudokuSolverEngine.java SudokuServer.java
   java SudokuServer
   ```
3. Open the URL printed in the console (usually **http://localhost:8080**).
