<#
EVCarHUD Auto Runner V1 · bộ điều phối PowerShell

  AUTO_RUNNER.ps1 -Action Install    cài Task Scheduler (khi đăng nhập + mỗi 10 phút) và git hook
  AUTO_RUNNER.ps1 -Action Start      bật lịch chạy liên tục và chạy một vòng ngay
  AUTO_RUNNER.ps1 -Action Stop       tắt lịch, dừng chu kỳ AI đang chạy (WIP được snapshot)
  AUTO_RUNNER.ps1 -Action Status     trạng thái Runner, AI, hạn mức, phát hành
  AUTO_RUNNER.ps1 -Action Tick       một vòng (Task Scheduler gọi)
  AUTO_RUNNER.ps1 -Action Publish    chỉ phát hành APK mới lên Google Drive
  AUTO_RUNNER.ps1 -Action Accept -Version R18.0 [-TaskFile MASTER_TASK_X.md]   mở cổng sau nghiệm thu
  AUTO_RUNNER.ps1 -Action Develop [-Reason "..."]                               mở cổng phát triển, R18 CHƯA nghiệm thu
  AUTO_RUNNER.ps1 -Action Report                                                báo cáo tiến độ (như /status)
  AUTO_RUNNER.ps1 -Action Hold -Reason "..."                                    đóng cổng
  AUTO_RUNNER.ps1 -Action Uninstall  gỡ tác vụ lịch

Logic nằm trong tools\autorunner\runner.py (Python 3). Nhật ký: .autorunner\runner.log, errors.log, logs\.
#>
param(
    [ValidateSet('Install', 'Uninstall', 'Start', 'Stop', 'Status', 'Tick', 'Publish', 'Accept', 'Hold', 'Develop', 'Report', 'Probe')]
    [string]$Action = 'Status',
    [string]$Version,
    [string]$TaskFile,
    [string]$Reason = 'Tạm giữ theo yêu cầu người dùng'
)

$ErrorActionPreference = 'Stop'
$Repo = Split-Path -Parent $MyInvocation.MyCommand.Path
$Core = Join-Path $Repo 'tools\autorunner\runner.py'
$Home2 = Join-Path $Repo '.autorunner'
$TaskName = 'EVCarHUD Auto Runner'
New-Item -ItemType Directory -Force $Home2 | Out-Null
[Console]::OutputEncoding = [Text.Encoding]::UTF8
$env:PYTHONIOENCODING = 'utf-8'
$env:PYTHONUTF8 = '1'

function Write-PsLog([string]$msg) {
    $line = "{0} PS    {1}" -f (Get-Date -Format 'yyyy-MM-ddTHH:mm:sszzz'), $msg
    Add-Content -Path (Join-Path $Home2 'runner.log') -Value $line -Encoding utf8
    Write-Output $line
}

# Bổ sung PATH cho môi trường Task Scheduler (CLI AI, rclone, git)
$extra = @(
    "$env:USERPROFILE\.local\bin", "$env:APPDATA\npm", "$env:LOCALAPPDATA\Microsoft\WinGet\Links",
    "$env:ProgramFiles\Git\cmd", "$env:LOCALAPPDATA\Android\Sdk\platform-tools"
) + (Get-ChildItem "$env:LOCALAPPDATA\Microsoft\WinGet\Packages\Rclone.Rclone*\rclone-*" -Directory -ErrorAction SilentlyContinue | ForEach-Object FullName)
foreach ($p in $extra) { if ((Test-Path $p) -and ($env:PATH -notlike "*$p*")) { $env:PATH = "$p;$env:PATH" } }

function Get-Python {
    foreach ($c in @('python.exe', 'py.exe')) {
        $cmd = Get-Command $c -ErrorAction SilentlyContinue
        if ($cmd) { return $cmd.Source }
    }
    foreach ($p in (Get-ChildItem 'C:\Python3*\python.exe' -ErrorAction SilentlyContinue)) { return $p.FullName }
    throw 'Không tìm thấy Python 3'
}

function Invoke-Core([string[]]$CoreArgs) {
    $py = Get-Python
    & $py $Core @CoreArgs | Out-Host
    return $LASTEXITCODE
}

switch ($Action) {
    'Install' {
        Invoke-Core @('install-hooks') | Out-Null
        $ps = (Get-Command powershell.exe).Source
        $arg = "-NoProfile -NonInteractive -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$($MyInvocation.MyCommand.Path)`" -Action Tick"
        # conhost --headless: không chớp cửa sổ mỗi lần chạy (Windows 11)
        # Parallel: tick mới vẫn chạy khi một chu kỳ AI dài đang giữ khóa, để watchdog + Bridge GitHub hoạt động;
        # khóa .autorunner\lock đảm bảo chỉ một AI chạy.
        $taskAction = New-ScheduledTaskAction -Execute "$env:WINDIR\System32\conhost.exe" -Argument "--headless `"$ps`" $arg" -WorkingDirectory $Repo
        $logon = New-ScheduledTaskTrigger -AtLogOn -User "$env:USERDOMAIN\$env:USERNAME"
        $logon.Delay = 'PT2M'
        $every = New-ScheduledTaskTrigger -Once -At (Get-Date).AddMinutes(1) -RepetitionInterval (New-TimeSpan -Minutes 10)
        $settings = New-ScheduledTaskSettingsSet -MultipleInstances Parallel -StartWhenAvailable `
            -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -ExecutionTimeLimit (New-TimeSpan -Hours 5 -Minutes 30) `
            -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 5)
        $principal = New-ScheduledTaskPrincipal -UserId "$env:USERDOMAIN\$env:USERNAME" -LogonType Interactive -RunLevel Limited
        Register-ScheduledTask -TaskName $TaskName -Action $taskAction -Trigger @($logon, $every) -Settings $settings `
            -Principal $principal -Description 'EVCarHUD Auto Runner V1: điều phối Codex/Claude tuần tự, phát hành APK lên Google Drive' -Force | Out-Null
        Write-PsLog "đã cài tác vụ '$TaskName' (đăng nhập + mỗi 10 phút)"
    }
    'Uninstall' {
        Unregister-ScheduledTask -TaskName $TaskName -Confirm:$false -ErrorAction SilentlyContinue
        Write-PsLog "đã gỡ tác vụ '$TaskName'"
    }
    'Start' {
        if (-not (Get-ScheduledTask -TaskName $TaskName -ErrorAction SilentlyContinue)) { & $MyInvocation.MyCommand.Path -Action Install }
        Invoke-Core @('start') | Out-Null
        Enable-ScheduledTask -TaskName $TaskName | Out-Null
        Start-ScheduledTask -TaskName $TaskName
        Write-PsLog 'START_AUTO: đã bật lịch và chạy một vòng'
    }
    'Stop' {
        Disable-ScheduledTask -TaskName $TaskName -ErrorAction SilentlyContinue | Out-Null
        Invoke-Core @('stop') | Out-Null
        Write-PsLog 'STOP_AUTO: đã tắt lịch'
    }
    'Status' {
        Invoke-Core @('status') | Out-Null
        $t = Get-ScheduledTask -TaskName $TaskName -ErrorAction SilentlyContinue
        if ($t) {
            $i = Get-ScheduledTaskInfo -TaskName $TaskName
            Write-Output ("Task Scheduler: {0} · lần chạy trước {1} (mã {2}) · lần tới {3}" -f $t.State, $i.LastRunTime, $i.LastTaskResult, $i.NextRunTime)
        } else { Write-Output 'Task Scheduler: chưa cài (chạy START_AUTO.cmd)' }
        $latest = Join-Path $Repo 'LATEST_RELEASE.md'
        if (Test-Path $latest) { Get-Content $latest -Encoding utf8 | Select-Object -First 6 }
        Write-Output ''
        Write-Output '--- 15 dòng nhật ký cuối ---'
        Get-Content (Join-Path $Home2 'runner.log') -Encoding utf8 -Tail 15 -ErrorAction SilentlyContinue
    }
    'Tick' {
        try { $code = Invoke-Core @('tick'); exit $code }
        catch { Write-PsLog "LỖI tick: $_"; Add-Content (Join-Path $Home2 'errors.log') "$(Get-Date -Format o) PS $_" -Encoding utf8; exit 1 }
    }
    'Publish' { exit (Invoke-Core @('publish')) }
    'Probe' { exit (Invoke-Core @('probe-agents')) }
    'Accept' {
        if (-not $Version) { throw 'Cần -Version, ví dụ -Version R18.0' }
        $a = @('accept', $Version); if ($TaskFile) { $a += @('--task', $TaskFile) }
        exit (Invoke-Core $a)
    }
    'Hold' { exit (Invoke-Core @('hold', $Reason)) }
    'Develop' { if ($PSBoundParameters.ContainsKey('Reason')) { exit (Invoke-Core @('develop', $Reason)) } else { exit (Invoke-Core @('develop')) } }
    'Report' { exit (Invoke-Core @('report')) }
}
