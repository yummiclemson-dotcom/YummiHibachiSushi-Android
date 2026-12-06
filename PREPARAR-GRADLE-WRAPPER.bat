@echo off
setlocal EnableExtensions
cd /d "%~dp0"
set "VERSION=8.9"
set "ZIP=%TEMP%\gradle-%VERSION%-bin.zip"
set "DIST=%TEMP%\yummi-gradle-%VERSION%"
set "EXPECTED=d725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab"
echo.
echo Yummi Hibachi ^& Sushi - Preparar Gradle Wrapper
echo Se descargara Gradle %VERSION% desde el servidor oficial.
echo.
where java >nul 2>nul
if errorlevel 1 (
  echo ERROR: Java no esta instalado o no esta en PATH.
  echo Instala Android Studio, que incluye un JDK, y vuelve a intentarlo.
  pause
  exit /b 1
)
if not exist "%ZIP%" (
  echo Descargando Gradle %VERSION%...
  powershell -NoProfile -ExecutionPolicy Bypass -Command "Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-%VERSION%-bin.zip' -OutFile '%ZIP%'"
  if errorlevel 1 goto download_error
)
echo Verificando SHA-256 del ZIP...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$h=(Get-FileHash -Algorithm SHA256 '%ZIP%').Hash.ToLower(); if ($h -ne '%EXPECTED%') { Write-Error ('Checksum incorrecto: '+$h); exit 2 }"
if errorlevel 1 goto checksum_error
if not exist "%DIST%\gradle-%VERSION%\bin\gradle.bat" (
  echo Extrayendo Gradle...
  if exist "%DIST%" rmdir /s /q "%DIST%"
  mkdir "%DIST%"
  powershell -NoProfile -ExecutionPolicy Bypass -Command "Expand-Archive -LiteralPath '%ZIP%' -DestinationPath '%DIST%' -Force"
  if errorlevel 1 goto extract_error
)
echo Generando Gradle Wrapper del proyecto...
call "%DIST%\gradle-%VERSION%\bin\gradle.bat" wrapper --gradle-version %VERSION% --distribution-type bin --gradle-distribution-sha256-sum %EXPECTED%
if errorlevel 1 goto wrapper_error
if not exist "gradle\wrapper\gradle-wrapper.jar" goto missing_jar
for %%F in (gradlew gradlew.bat gradle\wrapper\gradle-wrapper.jar gradle\wrapper\gradle-wrapper.properties) do if not exist "%%F" goto missing_file
echo.
echo Wrapper creado. Verificando SHA-256 del JAR oficial...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$h=(Get-FileHash -Algorithm SHA256 'gradle\wrapper\gradle-wrapper.jar').Hash.ToLower(); if ($h -ne '498495120a03b9a6ab5d155f5de3c8f0d986a449153702fb80fc80e134484f17') { Write-Error ('Checksum del Wrapper JAR no coincide: '+$h); exit 3 }; Write-Host 'Gradle Wrapper JAR: OK'"
if errorlevel 1 goto jar_checksum_error
echo.
echo LISTO. Ya puedes abrir el proyecto en Android Studio y sincronizarlo.
echo Para compilar desde esta carpeta: gradlew.bat assembleDebug
pause
exit /b 0
:download_error
echo ERROR al descargar Gradle. Revisa tu conexion e intenta de nuevo.
goto fail
:checksum_error
echo ERROR: el ZIP descargado no coincide con el checksum oficial. No se ejecutara.
goto fail
:extract_error
echo ERROR al extraer Gradle.
goto fail
:wrapper_error
echo ERROR al generar el Wrapper.
goto fail
:missing_jar
echo ERROR: no se genero gradle-wrapper.jar.
goto fail
:missing_file
echo ERROR: falta uno de los archivos del Wrapper.
goto fail
:jar_checksum_error
echo ERROR: el JAR del Wrapper no paso la verificacion oficial.
goto fail
:fail
pause
exit /b 1
