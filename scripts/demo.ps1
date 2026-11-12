param([string]$BaseUrl = 'http://127.0.0.1:8080')
$ErrorActionPreference = 'Stop'
$project = Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/v1/projects" -ContentType 'application/json' -Body (@{
    name = 'Demo monolith'; path = 'demo-monolith'
} | ConvertTo-Json)
$run = Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/v1/projects/$($project.id)/runs" -ContentType 'application/json' -Body (@{
    task = 'Reconstruct the main components and their dependencies. Cite source files.'
} | ConvertTo-Json)
$deadline = (Get-Date).AddMinutes(4)
do {
    Start-Sleep -Milliseconds 500
    $run = Invoke-RestMethod -Uri "$BaseUrl/api/v1/runs/$($run.id)"
} while ($run.status -in @('QUEUED', 'RUNNING') -and (Get-Date) -lt $deadline)
if ($run.status -ne 'COMPLETED') { throw "Run stopped with status $($run.status): $($run.error)" }
$run | ConvertTo-Json -Depth 20
Write-Output "Steps: $BaseUrl/api/v1/runs/$($run.id)/steps"
Write-Output "Report: $BaseUrl/api/v1/runs/$($run.id)/report"
