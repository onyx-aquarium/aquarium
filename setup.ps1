param([ipaddress]$Address = '127.0.0.1')
$ErrorActionPreference = 'Stop'
if ($Address.AddressFamily -ne 'InterNetwork' -or $Address.Equals([ipaddress]::Any)) {
    throw 'Specify a single local IPv4 address.'
}
Push-Location $PSScriptRoot
try {
    Get-Command mkcert -ErrorAction Stop | Out-Null
    $ip = $Address.IPAddressToString
    if ($ip -ne '127.0.0.1') {
        Get-NetIPAddress -IPAddress $ip -AddressFamily IPv4 -ErrorAction Stop | Out-Null
    }
    New-Item -ItemType Directory -Force -Path certs | Out-Null
    $names = @('localhost', '127.0.0.1')
    if ($ip -ne '127.0.0.1') { $names += $ip }
    mkcert -cert-file certs/cert.pem -key-file certs/key.pem @names
    if ($LASTEXITCODE -ne 0) { throw 'mkcert failed' }

    if (Test-Path -LiteralPath .env) {
        $raw = Get-Content -Raw -LiteralPath .env
        if ($raw -notmatch '(?m)^DB_PASSWORD=\S+') { throw 'DB_PASSWORD missing in .env' }
        if ($raw -notmatch '(?m)^BIND_ADDRESS=') { $raw += "`nBIND_ADDRESS=$ip" }
        $raw = $raw -replace '(?m)^BIND_ADDRESS=[^\r\n]*', "BIND_ADDRESS=$ip"
    } else {
        $bytes = New-Object byte[] 32
        $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
        try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
        $raw = "DB_PASSWORD=$([BitConverter]::ToString($bytes).Replace('-', ''))`nBIND_ADDRESS=$ip"
    }
    [IO.File]::WriteAllText((Join-Path $PSScriptRoot '.env'), $raw.TrimEnd() + "`n")
    Write-Output "https://${ip}:8443"
} finally {
    Pop-Location
}
