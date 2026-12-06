$ErrorActionPreference = "Stop"

$iscc = "C:\Program Files (x86)\Inno Setup 6\ISCC.exe"
if (-not (Test-Path $iscc)) {
    choco install innosetup -y --no-progress
}

New-Item -ItemType Directory -Force -Path exe-out | Out-Null

$fullSrc = (Resolve-Path "desktopApp\build\compose\binaries\main\app\MilkSocietyAuditGenerator").Path
$fullIss = @"
[Setup]
AppId={{B7A1E8F2-3C4D-4E5F-8A9B-1C2D3E4F5A6B}
AppName=Milk Society Audit Report Generator
AppVersion=1.6.0
AppPublisher=MPCS Audit
DefaultDirName={localappdata}\Programs\MilkSocietyAuditGenerator
DefaultGroupName=MPCS Audit
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
OutputDir=exe-out
OutputBaseFilename=MilkSocietyAuditGenerator-1.6.0-Setup
Compression=lzma
SolidCompression=yes
WizardStyle=modern
[Tasks]
Name: "desktopicon"; Description: "Create a Desktop shortcut"; GroupDescription: "Shortcuts:"
[Files]
Source: "$fullSrc\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs
[Icons]
Name: "{group}\Milk Society Audit Generator"; Filename: "{app}\MilkSocietyAuditGenerator.exe"
Name: "{autodesktop}\Milk Society Audit Generator"; Filename: "{app}\MilkSocietyAuditGenerator.exe"; Tasks: desktopicon
[Run]
Filename: "{app}\MilkSocietyAuditGenerator.exe"; Description: "Launch Milk Society Audit Generator"; Flags: nowait postinstall skipifsilent
"@
Set-Content -Path full.iss -Value $fullIss -Encoding UTF8

$liteSrc = (Resolve-Path "lite-img\MilkAuditLite").Path
$liteIss = @"
[Setup]
AppId={{C9F3A1D4-7E2B-4F8A-9C1D-3B5E7F9A2C4D}
AppName=Milk Audit Lite (WebView2)
AppVersion=1.6.0
AppPublisher=MPCS Audit
DefaultDirName={localappdata}\Programs\MilkAuditLite
DefaultGroupName=MPCS Audit
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
OutputDir=exe-out
OutputBaseFilename=MilkAuditLite-1.6.0-Setup
Compression=lzma
SolidCompression=yes
WizardStyle=modern
[Tasks]
Name: "desktopicon"; Description: "Create a Desktop shortcut"; GroupDescription: "Shortcuts:"
[Files]
Source: "$liteSrc\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs
[Icons]
Name: "{group}\Milk Audit Lite"; Filename: "{app}\MilkAuditLite.exe"
Name: "{autodesktop}\Milk Audit Lite"; Filename: "{app}\MilkAuditLite.exe"; Tasks: desktopicon
[Run]
Filename: "{app}\MilkAuditLite.exe"; Description: "Launch Milk Audit Lite"; Flags: nowait postinstall skipifsilent
"@
Set-Content -Path lite.iss -Value $liteIss -Encoding UTF8

& $iscc full.iss
if ($LASTEXITCODE -ne 0) { throw "ISCC failed on full.iss with exit code $LASTEXITCODE" }
& $iscc lite.iss
if ($LASTEXITCODE -ne 0) { throw "ISCC failed on lite.iss with exit code $LASTEXITCODE" }

Get-ChildItem exe-out
