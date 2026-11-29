param(
    [string]$HtmlPath = (Join-Path $PSScriptRoot "..\build\poc_output\edge_tamil_poc.html"),
    [string]$OutPdfPath = (Join-Path $PSScriptRoot "..\build\poc_output\msedge_windows_tamil_poc.pdf")
)

$edgeCandidates = @(
    "$env:ProgramFiles(x86)\Microsoft\Edge\Application\msedge.exe",
    "$env:ProgramFiles\Microsoft\Edge\Application\msedge.exe",
    "msedge.exe"
)

$edgeExe = $edgeCandidates | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $edgeExe) {
    $cmd = Get-Command msedge.exe -ErrorAction SilentlyContinue
    if ($cmd) { $edgeExe = $cmd.Source }
}
if (-not $edgeExe) {
    Write-Error "Microsoft Edge (msedge.exe) not found. Install/verify Edge and retry."
    exit 1
}

$resolvedHtml = (Resolve-Path $HtmlPath).Path
$outFull = [System.IO.Path]::GetFullPath($OutPdfPath)
New-Item -ItemType Directory -Force -Path ([System.IO.Path]::GetDirectoryName($outFull)) | Out-Null

$tmpProfile = Join-Path $env:TEMP ("mpcs_edge_" + [Guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Force -Path $tmpProfile | Out-Null

try {
    $fileUri = ([System.Uri]$resolvedHtml).AbsoluteUri
    & $edgeExe `
        --headless=new `
        --disable-gpu `
        --no-pdf-header-footer `
        "--user-data-dir=$tmpProfile" `
        "--print-to-pdf=$outFull" `
        "$fileUri"

    if (-not (Test-Path $outFull)) {
        Write-Error "Edge exited without creating $outFull"
        exit 1
    }
    Write-Host "Generated Windows Edge PDF cleanly: $outFull"
} finally {
    Remove-Item -Recurse -Force -ErrorAction SilentlyContinue $tmpProfile
}

