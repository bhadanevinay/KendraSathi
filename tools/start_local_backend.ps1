param(
    [string]$CredentialFile,
    [ValidateRange(1024,65535)][int]$Port = 10000
)
$ErrorActionPreference = 'Stop'
$projectRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$backendRoot = Join-Path $projectRoot 'backend'
$runtimeRoot = Join-Path $projectRoot '.tools'
New-Item -ItemType Directory -Force -Path $runtimeRoot | Out-Null
$portableNode = Join-Path $runtimeRoot 'node.exe'
$nodePath = if (Test-Path -LiteralPath $portableNode) { $portableNode } else { (Get-Command node -ErrorAction Stop).Source }
$nodeVersion = [version](& $nodePath -p 'process.versions.node')
if ($nodeVersion -lt [version]'24.12.0' -or $nodeVersion.Major -ne 24) { throw 'Use Node 24.12.0 or a newer Node 24 patch.' }
$firebaseConfig = Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $projectRoot 'android\app\google-services.json') | ConvertFrom-Json
$projectId = $firebaseConfig.project_info.project_id
if (-not $CredentialFile) {
    $CredentialFile = if ($env:GOOGLE_APPLICATION_CREDENTIALS) { $env:GOOGLE_APPLICATION_CREDENTIALS } else { Join-Path $backendRoot 'service-account.json' }
}
if (-not (Test-Path -LiteralPath $CredentialFile)) {
    throw 'Save the Firebase Admin service-account JSON at backend\service-account.json or pass -CredentialFile. The Android google-services.json is not an Admin credential.'
}
$credentialPath = (Resolve-Path -LiteralPath $CredentialFile).Path
$credential = Get-Content -Raw -Encoding UTF8 -LiteralPath $credentialPath | ConvertFrom-Json
if ($credential.type -ne 'service_account' -or $credential.project_id -ne $projectId -or -not $credential.private_key -or -not $credential.client_email) {
    throw 'The Admin credential must be a service account for the same Firebase project as Android.'
}
if (Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue) { throw "Port $Port is already in use. Check the existing service before starting another backend." }
Push-Location $backendRoot
try {
    & $nodePath (Join-Path $backendRoot 'node_modules\typescript\bin\tsc') -p tsconfig.json
    if ($LASTEXITCODE -ne 0) { throw 'Backend compilation failed.' }
    $taskEnvironment = @{}
    foreach ($key in @('NODE_ENV','HOST','PORT','FIREBASE_PROJECT_ID','GOOGLE_APPLICATION_CREDENTIALS','FIREBASE_PRIVATE_KEY','FIREBASE_CLIENT_EMAIL','FIRESTORE_EMULATOR_HOST','FIREBASE_AUTH_EMULATOR_HOST')) { $taskEnvironment[$key] = [Environment]::GetEnvironmentVariable($key,'Process') }
    try {
        $env:NODE_ENV = 'development'
        $env:HOST = '127.0.0.1'
        $env:PORT = $Port.ToString()
        $env:FIREBASE_PROJECT_ID = $projectId
        $env:GOOGLE_APPLICATION_CREDENTIALS = $credentialPath
        foreach ($key in @('FIREBASE_PRIVATE_KEY','FIREBASE_CLIENT_EMAIL','FIRESTORE_EMULATOR_HOST','FIREBASE_AUTH_EMULATOR_HOST')) { [Environment]::SetEnvironmentVariable($key,$null,'Process') }
        $process = Start-Process -FilePath $nodePath -ArgumentList @('dist/server.js') -WorkingDirectory $backendRoot -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $runtimeRoot "local-backend-$Port-stdout.log") -RedirectStandardError (Join-Path $runtimeRoot "local-backend-$Port-stderr.log")
        [IO.File]::WriteAllText((Join-Path $runtimeRoot 'local-backend.pid'),$process.Id.ToString())
        [IO.File]::WriteAllText((Join-Path $runtimeRoot 'local-backend.json'),(@{pid=$process.Id;port=$Port;projectId=$projectId}|ConvertTo-Json))
        Write-Output "Started local backend process $($process.Id) for $projectId at http://127.0.0.1:$Port/"
    } finally {
        foreach ($key in $taskEnvironment.Keys) { [Environment]::SetEnvironmentVariable($key,$taskEnvironment[$key],'Process') }
    }
} finally { Pop-Location }
