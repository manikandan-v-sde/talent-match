param(
    [string]$BaseUrl = "http://localhost:8080",
    [string]$ManagementUrl = "http://localhost:9080"
)

$ErrorActionPreference = "Stop"

function Invoke-TalentMatchApi {
    param(
        [Parameter(Mandatory = $true)]
        [string]$Method,
        [Parameter(Mandatory = $true)]
        [string]$Path,
        [string]$Token,
        [object]$Body
    )

    $request = @{
        Method = $Method
        Uri = "$BaseUrl$Path"
    }
    if (-not [string]::IsNullOrWhiteSpace($Token)) {
        $request.Headers = @{ Authorization = "Bearer $Token" }
    }
    if ($PSBoundParameters.ContainsKey("Body")) {
        $request.ContentType = "application/json"
        $request.Body = $Body | ConvertTo-Json -Compress -Depth 10
    }

    Invoke-RestMethod @request
}

function Get-HttpStatus {
    param([System.Management.Automation.ErrorRecord]$ErrorRecord)

    if ($ErrorRecord.Exception.Response -and $ErrorRecord.Exception.Response.StatusCode) {
        return [int]$ErrorRecord.Exception.Response.StatusCode
    }
    return 0
}

function Assert-ExpectedStatus {
    param(
        [string]$Method,
        [string]$Path,
        [string]$Token,
        [object]$Body,
        [int]$ExpectedStatus
    )

    $actualStatus = 0
    try {
        if ($PSBoundParameters.ContainsKey("Body")) {
            Invoke-TalentMatchApi -Method $Method -Path $Path -Token $Token -Body $Body | Out-Null
        }
        else {
            Invoke-TalentMatchApi -Method $Method -Path $Path -Token $Token | Out-Null
        }
        $actualStatus = 200
    }
    catch {
        $actualStatus = Get-HttpStatus $_
    }

    if ($actualStatus -ne $ExpectedStatus) {
        throw "Expected HTTP $ExpectedStatus from $Method $Path, got HTTP $actualStatus."
    }
}

$health = Invoke-RestMethod -Uri "$ManagementUrl/actuator/health/readiness"
if ($health.status -ne "UP") {
    throw "Gateway health check did not report UP."
}

$suffix = [guid]::NewGuid().ToString("N")
$user = Invoke-TalentMatchApi -Method "Post" -Path "/api/auth/register" -Body @{
    email = "gateway-test-$suffix@example.com"
    password = "password123"
    fullName = "Gateway Lifecycle Test"
}
$token = $user.accessToken
if ([string]::IsNullOrWhiteSpace($token)) {
    throw "Registration did not return an access token."
}

$generated = Invoke-TalentMatchApi -Method "Post" -Path "/api/recommendations" -Token $token -Body @{ limit = 10 }
if (@($generated).Count -eq 0) {
    throw "No recommendations were returned. Confirm the sample job catalog is populated."
}
$stored = Invoke-TalentMatchApi -Method "Get" -Path "/api/recommendations" -Token $token
if (@($stored).Count -ne @($generated).Count) {
    throw "Generated recommendations were not persisted."
}

$firstJobId = [string]$generated[0].jobId
$saved = Invoke-TalentMatchApi -Method "Post" -Path "/api/saved-jobs" -Token $token -Body @{ jobId = $firstJobId }
Assert-ExpectedStatus -Method "Post" -Path "/api/saved-jobs" -Token $token -Body @{ jobId = $firstJobId } -ExpectedStatus 409
$savedJobs = Invoke-TalentMatchApi -Method "Get" -Path "/api/saved-jobs" -Token $token
if (@($savedJobs).Count -ne 1) {
    throw "Saved job was not listed."
}

$application = Invoke-TalentMatchApi -Method "Post" -Path "/api/applications" -Token $token -Body @{
    jobId = $firstJobId
    notes = "Applied via gateway lifecycle test"
}
$updatedApplication = Invoke-TalentMatchApi -Method "Patch" -Path "/api/applications/$($application.id)" -Token $token -Body @{
    status = "INTERVIEW"
    notes = "Interview scheduled"
}
if ($updatedApplication.status -ne "INTERVIEW") {
    throw "Application status did not update."
}

if (@($generated).Count -gt 1) {
    $relevantJobId = [string]$generated[1].jobId
    Invoke-TalentMatchApi -Method "Post" -Path "/api/feedback" -Token $token -Body @{
        jobId = $relevantJobId
        type = "RELEVANT"
        comment = "Relevant gateway test result"
    } | Out-Null
}
Invoke-TalentMatchApi -Method "Post" -Path "/api/feedback/dismiss" -Token $token -Body @{
    jobId = $firstJobId
    comment = "Dismissed in gateway lifecycle test"
} | Out-Null

$regenerated = Invoke-TalentMatchApi -Method "Post" -Path "/api/recommendations" -Token $token -Body @{ limit = 10 }
foreach ($recommendation in $regenerated) {
    if ($recommendation.jobId -eq $firstJobId) {
        throw "Dismissed job returned in regenerated recommendations."
    }
}

Invoke-TalentMatchApi -Method "Delete" -Path "/api/saved-jobs/$firstJobId" -Token $token | Out-Null
$other = Invoke-TalentMatchApi -Method "Post" -Path "/api/auth/register" -Body @{
    email = "gateway-other-$suffix@example.com"
    password = "password123"
    fullName = "Other Gateway Test"
}
$otherToken = $other.accessToken
$otherSavedJobs = Invoke-TalentMatchApi -Method "Get" -Path "/api/saved-jobs" -Token $otherToken
$otherApplications = Invoke-TalentMatchApi -Method "Get" -Path "/api/applications" -Token $otherToken
if (@($otherSavedJobs).Count -ne 0 -or @($otherApplications).Count -ne 0) {
    throw "Lifecycle data was visible to another user."
}

Assert-ExpectedStatus -Method "Get" -Path "/api/recommendations/$($regenerated[0].id)" -Token $otherToken -ExpectedStatus 404

Write-Output ("Gateway lifecycle passed: {0} recommendations, save/duplicate/delete, application update, feedback/dismiss, and user isolation." -f @($stored).Count)
