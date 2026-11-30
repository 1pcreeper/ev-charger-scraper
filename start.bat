@echo off
:: 1. 啟用 Python 虛擬環境
call .venv\Scripts\activate

:: 2. 逐行讀取並匯入 .env 檔案中的變數
if exist .env (
    for /f "usebackq delims=" %%i in (".env") do (
        :: 忽略以 # 開頭的註解行
        echo %%i | findstr /b /c:"#" >nul
        if errorlevel 1 (
            set "%%i"
        )
    )
) else (
    echo [警告] 找不到 .env 檔案！
)

:: 3. 執行你的 Python 程式
python.exe ./backend/src/__main__.py
