param([switch]$NoBrowser)
$ErrorActionPreference = 'Stop'
$projectRoot = $PSScriptRoot
$softRoot = Join-Path (Split-Path $projectRoot -Parent) 'soft'
$backendRoot = Join-Path $projectRoot 'bankend\simcare_bankend'
$mavenWrapper = Join-Path $backendRoot 'mvnw.cmd'
$nginxRoot = Join-Path $softRoot 'nginx'
$redisRoot = Join-Path $softRoot 'Redis-x64-5.0.14.1\Redis-x64-5.0.14.1'
$javaExe = Join-Path $softRoot 'jdk1.8\bin\java.exe'
$redisExe = Join-Path $redisRoot 'redis-server.exe'
$nginxExe = Join-Path $nginxRoot 'nginx.exe'
$jar = Join-Path $backendRoot 'target\simcare-bankend-0.1.0.jar'

function Test-LocalPort([int]$Port) {
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $task = $client.ConnectAsync('127.0.0.1', $Port)
        return ($task.Wait(500) -and $client.Connected)
    } catch { return $false } finally { $client.Dispose() }
}

function Wait-LocalPort([int]$Port, [string]$Name, [int]$Seconds = 45) {
    $deadline = (Get-Date).AddSeconds($Seconds)
    while ((Get-Date) -lt $deadline) {
        if (Test-LocalPort $Port) { return }
        Start-Sleep -Milliseconds 500
    }
    throw "$Name 未能在 $Seconds 秒内启动。请查看对应服务日志。"
}

function Test-ExistingService([int]$Port, [string]$ExpectedExe, [string]$Name) {
    if (!(Test-LocalPort $Port)) { return $false }
    $listeners = @(Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue)
    foreach ($listener in $listeners) {
        $process = Get-CimInstance Win32_Process -Filter "ProcessId=$($listener.OwningProcess)"
        if ($process.ExecutablePath -and [string]::Equals($process.ExecutablePath, $ExpectedExe, [System.StringComparison]::OrdinalIgnoreCase)) {
            if ($Port -eq 8090 -and $process.CommandLine -notlike '*simcare-bankend-0.1.0.jar*') { continue }
            Write-Host "[已运行] $Name（端口 $Port）" -ForegroundColor DarkGreen
            return $true
        }
    }
    throw "端口 $Port 已被其他程序占用，或无法确认进程身份。请检查后重试；脚本不会停止已有程序。"
}

function Get-LocalResponse([string]$Url) {
    # Explicitly bypass machine-wide HTTP proxies for local services.
    $request = [System.Net.HttpWebRequest]::Create($Url)
    $request.Proxy = $null
    $request.Timeout = 10000
    $response = $request.GetResponse()
    try {
        $reader = New-Object System.IO.StreamReader($response.GetResponseStream())
        try { return $reader.ReadToEnd() } finally { $reader.Dispose() }
    } finally { $response.Dispose() }
}

$mutex = New-Object System.Threading.Mutex($false, 'Local\SimCareOneClickStart')
$locked = $false
try {
    $locked = $mutex.WaitOne(0)
    if (!$locked) { throw '另一个启动脚本正在运行，请等待启动完成。' }
    Write-Host '正在启动 SimCare...' -ForegroundColor Cyan
    foreach ($file in @($javaExe, $redisExe, $nginxExe, $mavenWrapper,
        (Join-Path $backendRoot 'pom.xml'),
        (Join-Path $redisRoot 'redis.windows.conf'),
        (Join-Path $backendRoot 'application-local.properties'),
        (Join-Path $nginxRoot 'conf\nginx.conf'),
        (Join-Path $nginxRoot 'simcare\index.html'))) {
        if (!(Test-Path -LiteralPath $file -PathType Leaf)) { throw "缺少文件：$file" }
    }
    if (!(Test-ExistingService 6379 $redisExe 'Redis')) {
        Start-Process -FilePath $redisExe -ArgumentList 'redis.windows.conf','--bind','127.0.0.1' -WorkingDirectory $redisRoot -WindowStyle Hidden
        Wait-LocalPort 6379 'Redis'
        Write-Host '[启动成功] Redis'
    }
    # Windows locks the running JAR: stop only the verified SimCare listener before packaging.
    if (Test-ExistingService 8090 $javaExe '后端') {
        $listeners = @(Get-NetTCPConnection -LocalPort 8090 -State Listen)
        $backendIds = @($listeners.OwningProcess | Select-Object -Unique)
        foreach ($backendId in $backendIds) {
            $running = Get-CimInstance Win32_Process -Filter "ProcessId=$backendId"
            if (![string]::Equals($running.ExecutablePath, $javaExe, [System.StringComparison]::OrdinalIgnoreCase) -or
                $running.CommandLine -notlike '*simcare-bankend-0.1.0.jar*') {
                throw '无法确认后端进程身份，已停止打包操作。'
            }
        }
        foreach ($backendId in $backendIds) {
            $oldProcess = Get-Process -Id $backendId -ErrorAction SilentlyContinue
            if ($oldProcess -and !$oldProcess.HasExited) {
                Stop-Process -Id $backendId -Force
                if (!$oldProcess.WaitForExit(15000)) { throw '旧后端未停止，不能覆盖运行包。' }
            }
        }
        Write-Host '[已停止] 旧后端，准备重新打包'
    }
    Write-Host '[正在打包] Java 后端，请等待 Maven 完成...' -ForegroundColor Cyan
    $previousJavaHome = $env:JAVA_HOME
    Push-Location $backendRoot
    try {
        $env:JAVA_HOME = Split-Path (Split-Path $javaExe -Parent) -Parent
        & $mavenWrapper '-B' '-DskipTests' 'package'
        if ($LASTEXITCODE -ne 0) { throw "Maven 打包失败（退出码 $LASTEXITCODE），未启动后端。请修复上方错误后重试。" }
        if (!(Test-Path -LiteralPath $jar -PathType Leaf)) { throw '打包未生成预期的后端 JAR，已停止启动。' }
    } finally {
        $env:JAVA_HOME = $previousJavaHome
        Pop-Location
    }
    Write-Host '[打包成功] 正在运行新版本后端' -ForegroundColor Green
    if (!(Test-LocalPort 8090)) {
        $backendProcess = Start-Process -FilePath $javaExe -ArgumentList '-jar','target/simcare-bankend-0.1.0.jar' -WorkingDirectory $backendRoot -WindowStyle Hidden -RedirectStandardOutput (Join-Path $backendRoot 'target\server.log') -RedirectStandardError (Join-Path $backendRoot 'target\server-error.log') -PassThru
        $backendProcess.Id | Set-Content -LiteralPath (Join-Path $backendRoot 'target\server.pid')
        Wait-LocalPort 8090 '后端'
        Write-Host '[启动成功] 后端'
    } else { throw '打包期间端口 8090 被占用，未启动新后端。' }
    if (!(Test-ExistingService 80 $nginxExe 'Nginx')) {
        Push-Location $nginxRoot
        try {
            & $nginxExe -t
            if ($LASTEXITCODE -ne 0) { throw 'Nginx 配置检查失败。' }
            Start-Process -FilePath $nginxExe -WorkingDirectory $nginxRoot -WindowStyle Hidden
        } finally { Pop-Location }
        Wait-LocalPort 80 'Nginx'
        Write-Host '[启动成功] Nginx'
    }
    $html = Get-LocalResponse 'http://127.0.0.1/'
    if ($html -notmatch 'SimCare') { throw '网页响应不是预期的 SimCare 页面，请检查 Nginx 配置。' }
    $captcha = Get-LocalResponse 'http://127.0.0.1/api/v1/auth/captcha' | ConvertFrom-Json
    if ($captcha.code -ne 'OK') { throw '验证码接口检查失败，请检查后端和 Redis。' }
    Write-Host "`n项目已启动：http://127.0.0.1/" -ForegroundColor Green
    Write-Host '后端端口：8090。关闭本窗口不会停止服务。'
    Write-Host 'Java 后端已重新打包运行（跳过测试）；前端使用现有部署版本。'
    if (!$NoBrowser) { Start-Process 'http://127.0.0.1/' }
} catch {
    Write-Host "`n启动未完成：$($_.Exception.Message)" -ForegroundColor Red
    Write-Host "后端日志：$backendRoot\target\server.log"
    Write-Host "Nginx 日志：$nginxRoot\logs\error.log"
    exit 1
} finally {
    if ($locked) { $mutex.ReleaseMutex() }
    $mutex.Dispose()
}