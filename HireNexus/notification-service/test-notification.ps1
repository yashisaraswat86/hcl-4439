$ErrorActionPreference = 'Stop'
$body = @{
 eventId = [guid]::NewGuid().ToString()
 eventType = 'INTERVIEW_SCHEDULED'
 recipientEmail = 'candidate@example.com'
 recipientName = 'Demo Candidate'
 jobTitle = 'Java Backend Developer'
 scheduledAt = '2027-01-10 11:00 IST'
 meetingLink = 'https://meet.google.com/example'
} | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri 'http://localhost:9091/api/notifications/test' -ContentType 'application/json' -Body $body
Write-Host 'Open http://localhost:8025 to view the captured email.'
