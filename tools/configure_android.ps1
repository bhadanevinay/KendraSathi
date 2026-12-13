param(
    [Parameter(Mandatory=$true)][string]$FirebaseConfig,
    [string]$BackendUrl
)
$ErrorActionPreference = 'Stop'
$projectRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$config = Get-Content -Raw -Encoding UTF8 -LiteralPath $FirebaseConfig | ConvertFrom-Json
$clients = @($config.client | Where-Object { $_.client_info.android_client_info.package_name -eq 'in.kendrasathi.app' })
if ($clients.Count -ne 1) { throw 'Configuration must contain exactly one in.kendrasathi.app Android client.' }
$web = @($clients.oauth_client | Where-Object { $_.client_type -eq 3 }) | Select-Object -First 1
if ($BackendUrl) {
    $uri = [Uri]$BackendUrl
    if (-not $uri.IsAbsoluteUri -or $uri.Scheme -ne 'https' -or -not $uri.Host.EndsWith('.onrender.com') -or $uri.UserInfo -or $uri.Query) { throw 'Use the provided HTTPS onrender.com backend URL.' }
}
$destination = Join-Path $projectRoot 'android\app\google-services.json'
if ([System.IO.Path]::GetFullPath($FirebaseConfig) -ne $destination) { Copy-Item -LiteralPath $FirebaseConfig -Destination $destination }
$properties = Join-Path $projectRoot 'android\local.properties'
$lines = if (Test-Path -LiteralPath $properties) { @(Get-Content -LiteralPath $properties) } else { @() }
if ($BackendUrl) { $lines = @($lines | Where-Object { $_ -notmatch '^backend\.url=' }); $lines += 'backend.url=' + $BackendUrl.TrimEnd('/') + '/' }
if ($web) { $lines = @($lines | Where-Object { $_ -notmatch '^google\.webClientId=' }); $lines += 'google.webClientId=' + $web.client_id }
if (-not ($lines | Where-Object { $_ -match '^sdk\.dir=' }) -and $env:ANDROID_HOME) { $lines += 'sdk.dir=' + $env:ANDROID_HOME.Replace('\','/') }
[System.IO.File]::WriteAllText($properties,($lines -join "`n")+"`n",[System.Text.UTF8Encoding]::new($false))
Write-Output ('Configured Firebase project: ' + $config.project_info.project_id)
if (-not $web) { Write-Warning 'This file has no OAuth web client. Enable Google sign-in, add SHA fingerprints and download a refreshed JSON.' }
if (-not $BackendUrl -and -not ($lines | Where-Object { $_ -match '^backend\.url=https://' })) { Write-Warning 'Render backend URL still needs to be added after deployment.' }
