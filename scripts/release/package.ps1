param([Parameter(Mandatory)][string]$Version)
$ErrorActionPreference = 'Stop'
if ($Version -notmatch '^[a-zA-Z0-9][a-zA-Z0-9.-]{0,63}$') { throw '发布版本只允许字母、数字、点和横线' }
$taskRepo = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$taskJar = @(Get-ChildItem -LiteralPath (Join-Path $taskRepo 'services/target') -Filter '*.jar' -File)
if ($taskJar.Count -ne 1 -or -not (Test-Path -LiteralPath (Join-Path $taskRepo 'clientview/dist/index.html'))) { throw '先完成后端 test/package 和前端 test/build' }
$taskRelease = Join-Path $taskRepo "deliverables/releases/$Version"
if (Test-Path -LiteralPath $taskRelease) { throw '版本目录已存在，不覆盖已有发布包' }
New-Item -ItemType Directory -Path "$taskRelease/services/embedding","$taskRelease/frontend","$taskRelease/deploy/server" -Force | Out-Null
Copy-Item -LiteralPath $taskJar[0].FullName -Destination "$taskRelease/services/app.jar"
Copy-Item -LiteralPath (Join-Path $taskRepo 'clientview/dist') -Destination "$taskRelease/clientview/dist" -Recurse
Copy-Item -LiteralPath (Join-Path $taskRepo 'services/sql') -Destination "$taskRelease/services/sql" -Recurse
Get-ChildItem -LiteralPath (Join-Path $taskRepo 'deploy/server') -File | Copy-Item -Destination "$taskRelease/deploy/server"
Copy-Item -LiteralPath (Join-Path $taskRepo 'services/embedding/embed_server.py'),(Join-Path $taskRepo 'services/embedding/requirements.txt') -Destination "$taskRelease/services/embedding"
git -C $taskRepo rev-parse HEAD | Set-Content -LiteralPath "$taskRelease/source-revision.txt" -Encoding utf8
$taskHashes = Get-ChildItem -LiteralPath $taskRelease -File -Recurse | Get-FileHash -Algorithm SHA256 | ForEach-Object { "$($_.Hash.ToLower())  $([IO.Path]::GetRelativePath($taskRelease, $_.Path).Replace('\','/'))" }
[IO.File]::WriteAllText("$taskRelease/SHA256SUMS", ($taskHashes -join "`n") + "`n", [Text.Encoding]::ASCII)
tar -czf "$taskRelease.tar.gz" -C $taskRelease .
if ($LASTEXITCODE -ne 0) { throw '发布包压缩失败' }
Write-Output "$taskRelease.tar.gz"
