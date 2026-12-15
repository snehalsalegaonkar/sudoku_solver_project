@echo off
javac SudokuSolverEngine.java SudokuServer.java
if %errorlevel% neq 0 (
    pause
    exit /b %errorlevel%
)
java SudokuServer
