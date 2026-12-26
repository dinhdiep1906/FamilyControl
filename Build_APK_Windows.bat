@echo off
setlocal
cd /d "%~dp0"
echo Family Control - Android debug APK
if not defined JAVA_HOME set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
if not exist "%JAVA_HOME%\bin\java.exe" (
  echo Install Android Studio or set JAVA_HOME to JDK 17 or newer.
  pause
  exit /b 1
)
if not defined ANDROID_HOME set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
if not exist "%ANDROID_HOME%\platforms\android-35\android.jar" (
  echo Open Android Studio - SDK Manager - install Android SDK Platform 35.
  echo If SDK is installed elsewhere, set ANDROID_HOME to that path.
  pause
  exit /b 1
)
set "GRADLECACHE=%LOCALAPPDATA%\FamilyControlBuild"
set "GRADLEBAT=%GRADLECACHE%\gradle-8.11.1\bin\gradle.bat"
if exist "%GRADLEBAT%" goto build
echo Downloading official Gradle 8.11.1 and verifying SHA-256...
powershell -NoProfile -Command "$ErrorActionPreference='Stop'; $d=$env:GRADLECACHE; New-Item -ItemType Directory -Force -Path $d | Out-Null; $z=Join-Path $d 'gradle-8.11.1-bin.zip'; Invoke-WebRequest -UseBasicParsing 'https://services.gradle.org/distributions/gradle-8.11.1-bin.zip' -OutFile $z; if((Get-FileHash $z -Algorithm SHA256).Hash.ToLower() -ne 'f397b287023acdba1e9f6fc5ea72d22dd63669d59ed4a289a29b1a76eee151c6'){throw 'Gradle checksum failed';}; Expand-Archive -Path $z -DestinationPath $d -Force"
if errorlevel 1 goto failed
:build
call "%GRADLEBAT%" :app:assembleDebug --stacktrace
if errorlevel 1 goto failed
copy /Y "app\build\outputs\apk\debug\app-debug.apk" "%~dp0FamilyControl-v0.2-debug.apk"
if errorlevel 1 goto failed
echo.
echo APK complete: %~dp0FamilyControl-v0.2-debug.apk
pause
exit /b 0
:failed
echo.
echo Build failed. Check SDK 35, Build Tools 35.0.0 and internet access to Google and Gradle repositories.
pause
exit /b 1
