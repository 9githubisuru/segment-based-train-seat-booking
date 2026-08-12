# Fires N concurrent booking requests at the SAME seat and SAME leg to
# demonstrate the concurrency guarantee: exactly one should succeed (201),
# the rest should get a clean conflict (409) - never all succeeding, never
# an unhandled error.
#
# Usage:
#   .\test-concurrency.ps1
#   .\test-concurrency.ps1 -TrainRunId 2 -SeatId 5 -OriginStationId 1 -DestStationId 3 -Attempts 8

param(
    [string]$BaseUrl = "http://localhost:8081/api",
    [int]$TrainRunId = 1,
    [int]$SeatId = 1,
    [int]$OriginStationId = 1,
    [int]$DestStationId = 3,
    [int]$Attempts = 8
)

Write-Host "Firing $Attempts concurrent booking attempts at seat $SeatId, leg $OriginStationId -> $DestStationId, train run $TrainRunId ..." -ForegroundColor Cyan

$jobs = 1..$Attempts | ForEach-Object {
    $passengerNum = $_
    Start-Job -ScriptBlock {
        param($BaseUrl, $TrainRunId, $SeatId, $OriginStationId, $DestStationId, $passengerNum)

        $body = @{
            seatId          = $SeatId
            originStationId = $OriginStationId
            destStationId   = $DestStationId
            passengerName   = "Concurrent Passenger $passengerNum"
            passengerEmail  = "passenger$passengerNum@example.com"
        } | ConvertTo-Json

        try {
            $response = Invoke-WebRequest -Uri "$BaseUrl/train-runs/$TrainRunId/bookings" `
                -Method POST -Body $body -ContentType "application/json" -UseBasicParsing
            [PSCustomObject]@{ Passenger = $passengerNum; Status = $response.StatusCode; Result = "SUCCESS" }
        } catch {
            $status = $_.Exception.Response.StatusCode.value__
            [PSCustomObject]@{ Passenger = $passengerNum; Status = $status; Result = "REJECTED" }
        }
    } -ArgumentList $BaseUrl, $TrainRunId, $SeatId, $OriginStationId, $DestStationId, $passengerNum
}

$results = $jobs | Wait-Job | Receive-Job
$jobs | Remove-Job

$results | Sort-Object Passenger | Format-Table -AutoSize

$successes = ($results | Where-Object { $_.Result -eq "SUCCESS" }).Count
$rejections = ($results | Where-Object { $_.Result -eq "REJECTED" }).Count

Write-Host ""
Write-Host "Successes: $successes   Rejections (409): $rejections" -ForegroundColor Yellow

if ($successes -eq 1) {
    Write-Host "PASS: exactly one booking succeeded, as expected." -ForegroundColor Green
} else {
    Write-Host "UNEXPECTED: expected exactly 1 success, got $successes." -ForegroundColor Red
}
