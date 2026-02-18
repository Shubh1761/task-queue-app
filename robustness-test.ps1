# Robustness test script for Task Queue API
# Run with: .\robustness-test.ps1
# Make sure the app is running on http://localhost:8080

$baseUrl = "http://localhost:8080"
$passed = 0
$failed = 0

function Invoke-Api {
    param([string]$Endpoint, [hashtable]$Body)
    $json = $Body | ConvertTo-Json
    try {
        $r = Invoke-RestMethod -Uri "$baseUrl$Endpoint" -Method Post -ContentType "application/json" -Body $json -TimeoutSec 120
        return @{ success = $true; data = $r }
    } catch {
        return @{ success = $false; status = $_.Exception.Response.StatusCode.value__; error = $_.Exception.Message }
    }
}

function Test-Name { param([string]$Name) Write-Host "`n--- $Name ---" -ForegroundColor Cyan }
function Test-Pass { param([string]$Msg) Write-Host "  PASS: $Msg" -ForegroundColor Green; $script:passed++ }
function Test-Fail { param([string]$Msg) Write-Host "  FAIL: $Msg" -ForegroundColor Red; $script:failed++ }

# ----- Test 1: Duplicate task ID rejected -----
Test-Name "Test 1: Duplicate task ID rejected"
$r1 = Invoke-Api -Endpoint "/queueTask" -Body @{ id = "dup-1"; task = "t"; taskParams = @{}; time = 1 }
Start-Sleep -Seconds 2
$r2 = Invoke-Api -Endpoint "/queueTask" -Body @{ id = "dup-1"; task = "t"; taskParams = @{}; time = 1 }
if (-not $r2.success -and $r2.status -eq 409) { Test-Pass "Duplicate id returns 409" } else { Test-Fail "Expected 409 for duplicate id, got $($r2.status)" }

# ----- Test 2: Concurrent queue tasks (more than workers) -----
Test-Name "Test 2: Concurrent queue (8 tasks, 4 workers)"
$jobs = @()
1..8 | ForEach-Object {
    $i = $_
    $jobs += Start-Job -ScriptBlock {
        param($url, $id)
        $body = @{ id = $id; task = "concurrent"; taskParams = @{}; time = 2 } | ConvertTo-Json
        Invoke-RestMethod -Uri "$url/queueTask" -Method Post -ContentType "application/json" -Body $body -TimeoutSec 30
    } -ArgumentList $baseUrl, "concurrent-$i"
}
$results = $jobs | Wait-Job | Receive-Job
$jobs | Remove-Job -Force
$done = ($results | Where-Object { $_.status -eq "DONE" }).Count
if ($done -eq 8) { Test-Pass "All 8 tasks completed (DONE)" } else { Test-Fail "Expected 8 DONE, got $done" }

# ----- Test 3: checkStatus while task is running -----
Test-Name "Test 3: checkStatus while task running"
$longJob = Start-Job -ScriptBlock {
    param($url)
    $body = '{"id":"long-task","task":"long","taskParams":{},"time":5}'
    Invoke-RestMethod -Uri "$url/queueTask" -Method Post -ContentType "application/json" -Body $body -TimeoutSec 15
} -ArgumentList $baseUrl
Start-Sleep -Seconds 1
$statusReq = Invoke-Api -Endpoint "/checkStatus" -Body @{ id = "long-task" }
if ($statusReq.success -and ($statusReq.data.status -eq "RUNNING" -or $statusReq.data.status -eq "QUEUED")) {
    Test-Pass "checkStatus returned RUNNING or QUEUED while task in progress"
} else {
    Test-Fail "checkStatus did not show RUNNING/QUEUED (got $($statusReq.data.status))"
}
Invoke-Api -Endpoint "/stopTask" -Body @{ id = "long-task" } | Out-Null
$null = $longJob | Wait-Job -Timeout 5
$longJob | Remove-Job -Force

# ----- Test 4: stopTask while task is running -----
Test-Name "Test 4: stopTask while running"
$stopJob = Start-Job -ScriptBlock {
    param($url)
    $body = '{"id":"stop-running","task":"x","taskParams":{},"time":10}'
    Invoke-RestMethod -Uri "$url/queueTask" -Method Post -ContentType "application/json" -Body $body -TimeoutSec 20
} -ArgumentList $baseUrl
Start-Sleep -Seconds 2
$stopResult = Invoke-Api -Endpoint "/stopTask" -Body @{ id = "stop-running" }
$queueResult = $stopJob | Wait-Job -Timeout 5 | Receive-Job
$stopJob | Remove-Job -Force
if ($stopResult.success -and $stopResult.data.status -eq "STOPPED") { Test-Pass "stopTask returned STOPPED" } else { Test-Fail "stopTask did not return STOPPED" }
if ($queueResult.status -eq "STOPPED") { Test-Pass "queueTask response also got STOPPED" } else { Test-Fail "queueTask response expected STOPPED, got $($queueResult.status)" }

# ----- Test 5: stopTask while queued -----
Test-Name "Test 5: stopTask while queued"
# Fill all 4 workers with long tasks so next task stays queued
1..4 | ForEach-Object {
    Start-Job -ScriptBlock {
        param($url, $id)
        $body = @{ id = $id; task = "fill"; taskParams = @{}; time = 8 } | ConvertTo-Json
        Invoke-RestMethod -Uri "$url/queueTask" -Method Post -ContentType "application/json" -Body $body -TimeoutSec 15
    } -ArgumentList $baseUrl, "fill-$_" | Out-Null
}
Start-Sleep -Seconds 1
$queuedTask = Start-Job -ScriptBlock {
    param($url)
    $body = '{"id":"queued-stop","task":"q","taskParams":{},"time":3}'
    Invoke-RestMethod -Uri "$url/queueTask" -Method Post -ContentType "application/json" -Body $body -TimeoutSec 15
} -ArgumentList $baseUrl
Start-Sleep -Seconds 1
$stopQueued = Invoke-Api -Endpoint "/stopTask" -Body @{ id = "queued-stop" }
$queuedResponse = $queuedTask | Wait-Job -Timeout 5 | Receive-Job
Get-Job | Remove-Job -Force
if ($stopQueued.success -and $stopQueued.data.status -eq "STOPPED") { Test-Pass "stopTask on queued task returned STOPPED" } else { Test-Fail "stopTask on queued failed" }
if ($queuedResponse.status -eq "STOPPED") { Test-Pass "Original queueTask request unblocked with STOPPED" } else { Test-Fail "queueTask should get STOPPED, got $($queuedResponse.status)" }

# ----- Test 6: checkStatus for unknown id returns DONE -----
Test-Name "Test 6: checkStatus unknown id returns DONE"
$unknown = Invoke-Api -Endpoint "/checkStatus" -Body @{ id = "never-existed-123" }
if ($unknown.success -and $unknown.data.status -eq "DONE") { Test-Pass "Unknown id returns DONE" } else { Test-Fail "Expected DONE for unknown id" }

# ----- Summary -----
Write-Host "`n========== SUMMARY ==========" -ForegroundColor Yellow
Write-Host "Passed: $passed" -ForegroundColor Green
Write-Host "Failed: $failed" -ForegroundColor $(if ($failed -gt 0) { "Red" } else { "Green" })
