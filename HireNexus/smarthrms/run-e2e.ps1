param([switch]$SkipAI,[switch]$AllowCloudTests,[string]$BaseUrl="http://localhost:8087/api")
if (-not $AllowCloudTests) { throw "This legacy full-flow script uploads a synthetic PDF to S3. Run only with an isolated test database and bucket, and explicitly pass -AllowCloudTests. Use -SkipAI unless isolated Gemini testing is intended." }
$ErrorActionPreference = 'Stop'
if ($BaseUrl -notmatch '^http://(localhost|127\.0\.0\.1):[0-9]+/api$') { throw 'Only a loopback staging URL is allowed.' }
$base = $BaseUrl
$tag = [Guid]::NewGuid().ToString('N').Substring(0,10)
$pass = 'E2e@' + [Guid]::NewGuid().ToString('N')
$script:passed = 0
$script:failed = 0
function Api($method,$path,$token=$null,$body=$null) {
    $p = @{Method=$method; Uri="$base$path"; TimeoutSec=90; ErrorAction='Stop'}
    if ($token) { $p.Headers=@{Authorization="Bearer $token"} }
    if ($null -ne $body) { $p.ContentType='application/json'; $p.Body=($body | ConvertTo-Json -Depth 8 -Compress) }
    Invoke-RestMethod @p
}
function Check($name,[scriptblock]$work,[switch]$Optional) {
    try { $result = & $work; $script:passed++; Write-Host "PASS $name" -ForegroundColor Green; return $result }
    catch { $script:failed++; Write-Host "FAIL $name : $($_.Exception.Message)" -ForegroundColor Red; if ($_.ErrorDetails.Message) { Write-Host $_.ErrorDetails.Message }; if (-not $Optional) { throw } }
}
function Assert($condition,$message) { if (-not $condition) { throw $message } }
function Login($email,$password) { $r=Api POST '/auth/login' $null @{email=$email;password=$password}; Assert $r.accessToken 'Missing JWT'; $r.accessToken }
function Denied($path,$token,$expected) {
    try { $null=Api GET $path $token } catch { if ($_.Exception.Response -and [int]$_.Exception.Response.StatusCode -eq $expected) { return }; throw }; throw "Expected HTTP $expected"
}
function New-Pdf($path) {
    $stream='BT /F1 12 Tf 50 750 Td (Synthetic E2E candidate - Java Spring Boot MySQL REST APIs) Tj ET'
    $objects=@('<< /Type /Catalog /Pages 2 0 R >>','<< /Type /Pages /Kids [3 0 R] /Count 1 >>','<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>','<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>',"<< /Length $($stream.Length) >>`nstream`n$stream`nendstream")
    $s="%PDF-1.4`n"; $offsets=@(); for($i=0;$i -lt $objects.Count;$i++){ $offsets+=$s.Length; $s+="$($i+1) 0 obj`n$($objects[$i])`nendobj`n" }; $xref=$s.Length; $s+="xref`n0 6`n0000000000 65535 f `n"; foreach($o in $offsets){$s+=('{0:D10} 00000 n ' -f $o)+"`n"}; $s+="trailer`n<< /Size 6 /Root 1 0 R >>`nstartxref`n$xref`n%%EOF`n"; [IO.File]::WriteAllText($path,$s,[Text.Encoding]::ASCII)
}
$pdf=Join-Path ([IO.Path]::GetTempPath()) "hrms-$tag.pdf"
Write-Host "Test run: $tag (creates persistent synthetic records)"
$cred=Get-Credential -Message 'Enter existing SmartHRMS ADMIN email and password'
try {
    $admin=Check 'Admin login' { Login $cred.UserName $cred.GetNetworkCredential().Password }
    $null=Check 'Admin role' { Assert ((Api GET '/users/me' $admin).role -eq 'ADMIN') 'Not ADMIN' }
    $null=Check 'Anonymous access blocked' { Denied '/users/me' $null 401 }
    $re="recruiter.$tag@example.com"; $ie="interviewer.$tag@example.com"; $ce="candidate.$tag@example.com"
    $r=Check 'Create recruiter' { Api POST '/admin/users' $admin @{name="E2E Recruiter $tag";email=$re;password=$pass;role='RECRUITER'} }
    $i=Check 'Create interviewer' { Api POST '/admin/users' $admin @{name="E2E Interviewer $tag";email=$ie;password=$pass;role='INTERVIEWER'} }
    $rt=Check 'Recruiter login' { Login $re $pass }; $it=Check 'Interviewer login' { Login $ie $pass }
    $d=Check 'Create department' { Api POST '/departments' $admin @{name="E2E Engineering $tag";code="E$tag";description='Synthetic test'} }
    $desc='Java Spring Boot MySQL REST APIs development.'
    if (-not $SkipAI) { $ai=Check 'AI job description' { $x=Api POST '/ai/job-description' $rt @{title='Java Developer';skills='Java, Spring Boot, MySQL';experience='0-2 years';location='Noida';employmentType='Full-time'}; Assert $x.description 'Empty AI description'; $x } -Optional; if($ai.description){$desc=$ai.description.Substring(0,[Math]::Min(2000,$ai.description.Length))} }
    $j=Check 'Create job' { Api POST "/jobs?recruiterId=$($r.id)" $rt @{title="E2E Java Developer $tag";description=$desc;location='Noida';employmentType='Full-time';salaryMin=400000;salaryMax=600000} }
    $null=Check 'Publish job' { Assert ((Api PATCH "/jobs/$($j.id)/publish" $rt).status -eq 'PUBLISHED') 'Not published' }
    $null=Check 'Register candidate' { Api POST '/users/register' $null @{name="E2E Candidate $tag";email=$ce;password=$pass} }
    $ct=Check 'Candidate login' { Login $ce $pass }
    $null=Check 'Candidate cannot list admin users' { Denied '/admin/users' $ct 403 }
    New-Pdf $pdf
    $null=Check 'Upload synthetic PDF to S3' { $out=& curl.exe -sS --max-time 90 -w '\n%{http_code}' -H "Authorization: Bearer $ct" -F "file=@$pdf;type=application/pdf" "$base/candidates/resume"; Assert ($LASTEXITCODE -eq 0) 'curl failed'; Assert (($out | Select-Object -Last 1) -match '^2\d\d$') ($out -join ' ') }
    $null=Check 'Download resume' { $response=Invoke-WebRequest -UseBasicParsing -Uri "$base/candidates/resume" -Headers @{Authorization="Bearer $ct"} -TimeoutSec 90; Assert ($response.RawContentLength -gt 0) 'Empty PDF' }
    $a=Check 'Apply to job' { Api POST "/applications?jobId=$($j.id)" $ct }; $aid=$a.applicationId; Assert $aid 'Missing application ID'
    if (-not $SkipAI) { $null=Check 'AI resume analysis' { Assert ((Api POST "/ai/resume-analysis/$aid" $rt).analysis) 'Empty analysis' } -Optional }
    $null=Check 'Shortlist' { Assert ((Api PATCH "/applications/$aid/status" $rt @{status='SHORTLISTED'}).status -eq 'SHORTLISTED') 'Wrong status' }
    $null=Check 'Move to interview' { Assert ((Api PATCH "/applications/$aid/status" $rt @{status='INTERVIEW'}).status -eq 'INTERVIEW') 'Wrong status' }
    $scheduled = (Get-Date).AddSeconds(45)
    $iv=Check 'Schedule interview' { Api POST "/interviews?applicationId=$aid" $rt @{scheduledAt=$scheduled.ToString('yyyy-MM-ddTHH:mm:ss');durationMinutes=30;meetingLink='https://example.com/test';interviewerId=$i.id} }; $iid=$iv.interviewId
    if (-not $SkipAI) { $null=Check 'AI interview questions' { Assert ((Api POST "/ai/interview-questions/$iid" $it @{difficulty='MEDIUM';questionCount=3}).questions) 'Empty questions' } -Optional }
    $wait = [Math]::Max(0,[Math]::Ceiling(($scheduled - (Get-Date)).TotalSeconds)+2)
    if ($wait -gt 60) { throw 'Unexpected clock difference; check workspace timezone.' }
    if ($wait -gt 0) { Start-Sleep -Seconds $wait }
    $null=Check 'Complete interview' { Assert ((Api PATCH "/interviews/$iid/status" $rt @{status='COMPLETED'}).status -eq 'COMPLETED') 'Wrong status' }
    $null=Check 'Submit feedback' { Api POST "/interview-feedback/$iid" $it @{technicalRating=4;communicationRating=5;strengths='Java REST';improvementAreas='SQL';comments='Synthetic test feedback';recommendation='YES'} }
    if (-not $SkipAI) { $null=Check 'AI feedback summary' { Assert ((Api POST "/ai/feedback-summary/$iid" $rt).summary) 'Empty summary' } -Optional }
    $null=Check 'Select candidate' { Assert ((Api PATCH "/applications/$aid/status" $rt @{status='SELECTED'}).status -eq 'SELECTED') 'Wrong status' }
    $o=Check 'Create offer' { Api POST "/offers?applicationId=$aid" $rt @{offeredSalary=500000;joiningDate=(Get-Date).AddDays(30).ToString('yyyy-MM-dd');validUntil=(Get-Date).AddDays(7).ToString('yyyy-MM-dd')} }
    $null=Check 'Accept offer' { Assert ((Api PATCH "/offers/$($o.id)/status" $ct @{status='ACCEPTED'}).status -eq 'ACCEPTED') 'Wrong status' }
    $e=Check 'Onboard employee' { Api POST "/employees/onboard/$($o.id)" $rt @{departmentId=$d.id;designation='Java Developer'} }
    $null=Check 'Verify employee' { Assert ((Api GET "/employees/$($e.id)" $admin).employeeCode -eq $e.employeeCode) 'Employee mismatch' }
    $null=Check 'Verify hired application' { Assert ((Api GET "/applications/$aid" $ct).status -eq 'HIRED') 'Not hired' }
} catch { Write-Host 'Stopped: a required step failed.' -ForegroundColor Red; if ($script:failed -eq 0) {$script:failed++} }
finally { Remove-Item $pdf -ErrorAction SilentlyContinue; Write-Host "RESULT: $script:passed passed, $script:failed failed. Run ID: $tag"; if($SkipAI){Write-Host 'AI tests skipped.'} }
if($script:failed -gt 0){exit 1}
