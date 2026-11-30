$ErrorActionPreference = "Stop"
Write-Host "Building native Windows .msi installer via Gradle Compose Desktop..."
.\gradlew.bat :desktopApp:packageMsi :desktopApp:packageExe
Write-Host "Done! Check desktopApp\build\compose\binaries\main\msi\"

