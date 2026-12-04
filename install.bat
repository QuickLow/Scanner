@echo off
setlocal
set ADB=C:\Android\Sdk\platform-tools\adb.exe
set APK=%~dp0app\build\outputs\apk\debug\app-debug.apk

if not exist "%APK%" (
  echo APK belum ada. Jalankan: gradlew.bat assembleDebug
  pause
  exit /b 1
)

echo [1/4] Refresh koneksi ADB tanpa cabut kabel...
"%ADB%" reconnect >nul 2>&1
"%ADB%" wait-for-device

echo [2/4] Cek perangkat...
"%ADB%" devices

echo [3/4] Kirim dan pasang APK...
"%ADB%" push "%APK%" /data/local/tmp/app-debug.apk
"%ADB%" shell pm install -r /data/local/tmp/app-debug.apk

echo [4/4] Buka aplikasi...
"%ADB%" shell am start -n com.sharpscan.app/.MainActivity

echo.
echo Selesai.
pause
