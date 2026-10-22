# apply_zhedit.ps1 -- plain-text edit draft -> zh_cn.json (UTF-8 no BOM, LF)
# ASCII-only source on purpose (PowerShell 5.1 reads .ps1 as ANSI).
# Usage:
#   powershell -NoProfile -ExecutionPolicy Bypass -File tools\apply_zhedit.ps1            # full draft -> json
#   powershell -NoProfile -ExecutionPolicy Bypass -File tools\apply_zhedit.ps1 -DryRun    # compare only
#   powershell -NoProfile -ExecutionPolicy Bypass -File tools\apply_zhedit.ps1 -NewKeys [-DryRun]
#       -> merge only the keys of the "new keys" sheet into the json (the full draft is not required)
# Draft format (item 240): "### key" line, then the raw value text until the next "### key" line.
param(
  [switch]$DryRun,
  [switch]$NewKeys
)
$ErrorActionPreference = 'Stop'

$repo = Split-Path -Parent $PSScriptRoot
$json = Join-Path $repo 'src\main\resources\assets\mozzarella\lang\zh_cn.json'

# Chinese file names come from code points so that this source stays pure ASCII.
$draftName = 'zh_cn-' + [char]0x7F16 + [char]0x8F91 + [char]0x7A3F + '.md'
$newName = 'zh_cn-' + [char]0x65B0 + [char]0x952E + [char]0x7A3F + '.md'
$draftFull = Join-Path $repo $draftName
$draftNew = Join-Path $repo $newName
$draft = if ($NewKeys) { $draftNew } else { $draftFull }
if (-not (Test-Path $draft)) { throw ('draft not found: ' + $draft) }

$enc = New-Object System.Text.UTF8Encoding($false)
$keyLine = [regex]'^###\s+(\S+)\s*$'

function Unescape-Json([string]$s) {
  $sb = New-Object System.Text.StringBuilder
  $i = 0
  while ($i -lt $s.Length) {
    $c = $s[$i]
    if ($c -eq '\' -and ($i + 1) -lt $s.Length) {
      $n = $s[$i + 1]
      if ($n -eq 'n') { [void]$sb.Append("`n"); $i += 2 }
      elseif ($n -eq 't') { [void]$sb.Append("`t"); $i += 2 }
      elseif ($n -eq 'r') { [void]$sb.Append("`r"); $i += 2 }
      elseif ($n -eq '"') { [void]$sb.Append('"'); $i += 2 }
      elseif ($n -eq '\') { [void]$sb.Append('\'); $i += 2 }
      elseif ($n -eq '/') { [void]$sb.Append('/'); $i += 2 }
      elseif ($n -eq 'u') {
        $hex = $s.Substring($i + 2, 4)
        [void]$sb.Append([char][int]("0x$hex"))
        $i += 6
      } else { [void]$sb.Append($c); $i += 1 }
    } else { [void]$sb.Append($c); $i += 1 }
  }
  return $sb.ToString()
}

function Escape-Json([string]$s) {
  $sb = New-Object System.Text.StringBuilder
  foreach ($c in $s.ToCharArray()) {
    if ($c -eq '\') { [void]$sb.Append('\\') }
    elseif ($c -eq '"') { [void]$sb.Append('\"') }
    elseif ($c -eq "`n") { [void]$sb.Append('\n') }
    elseif ($c -eq "`r") { [void]$sb.Append('\r') }
    elseif ($c -eq "`t") { [void]$sb.Append('\t') }
    else { [void]$sb.Append($c) }
  }
  return $sb.ToString()
}

# A value block: the generator now writes "### key\n\n<value>\n\n" (one blank line after the key
# line since 2026/10/2, easier to read), so drop exactly one leading empty line and exactly one
# trailing empty line -- that restores every value byte for byte (including values that end with
# a newline of their own). Values in this project never start with an empty line.
function Join-Block($buf) {
  $from = 0
  $n = $buf.Count
  if ($n -gt 0 -and $buf[0] -eq '') { $from = 1 }
  if ($n -gt $from -and $buf[$n - 1] -eq '') { $n-- }
  if ($n -le $from) { return '' }
  return (($buf[$from..($n - 1)]) -join "`n")
}

# A "### X" line counts as a key only when X really is a key of the json, so a value that
# happens to contain such a line cannot be mistaken for a header.
#
# Stale-header guard (2026/10/2): a "### X" line whose X is NOT in the json used to be swallowed
# as value text of the previous block, which silently corrupted that neighbour whenever a key was
# removed from the json. No json value in this project contains a line starting with "### ", so we
# collect those lines and refuse the run instead of writing a poisoned draft.
$script:staleHeaders = New-Object System.Collections.ArrayList
function Read-Blocks([string]$path, $keySet) {
  $lines = [System.IO.File]::ReadAllLines($path, $enc)
  $out = New-Object System.Collections.ArrayList
  $curKey = $null
  $buf = New-Object System.Collections.ArrayList
  foreach ($ln in $lines) {
    $m = $keyLine.Match($ln)
    if ($m.Success -and $keySet.Contains($m.Groups[1].Value)) {
      if ($null -ne $curKey) {
        [void]$out.Add([pscustomobject]@{ Key = $curKey; Value = (Join-Block $buf) })
      }
      $curKey = $m.Groups[1].Value
      $buf = New-Object System.Collections.ArrayList
      continue
    }
    if ($m.Success) { [void]$script:staleHeaders.Add($m.Groups[1].Value) }
    if ($null -ne $curKey) { [void]$buf.Add($ln) }
  }
  if ($null -ne $curKey) {
    [void]$out.Add([pscustomobject]@{ Key = $curKey; Value = (Join-Block $buf) })
  }
  return $out
}

$rx = [regex]'^\s*"((?:[^"\\]|\\.)*)"\s*:\s*"(.*?)"\s*,?\s*$'
$jsonLines = [System.IO.File]::ReadAllLines($json, $enc)

$jsonKeys = New-Object System.Collections.Generic.List[string]
$jsonValues = @{}
foreach ($ln in $jsonLines) {
  $m = $rx.Match($ln)
  if ($m.Success) {
    $k = $m.Groups[1].Value
    $jsonKeys.Add($k)
    $jsonValues[$k] = (Unescape-Json $m.Groups[2].Value)
  }
}
$jsonSet = New-Object 'System.Collections.Generic.HashSet[string]'
foreach ($k in $jsonKeys) { [void]$jsonSet.Add($k) }

# @() so that a draft with a single entry still behaves like a collection ($pairs.Count etc.)
$pairs = @(Read-Blocks $draft $jsonSet)
Write-Output ("draft: " + $draft)
Write-Output ("parsed entries: " + $pairs.Count)

# Refuse to touch the json when the sheet still has headers for keys that no longer exist: those
# lines are being read as value text of the previous block, which would corrupt that neighbour.
if ($script:staleHeaders.Count -gt 0) {
  Write-Output ("STALE KEY HEADERS (" + $script:staleHeaders.Count + ") -- not in zh_cn.json:")
  foreach ($h in $script:staleHeaders) { Write-Output ("    " + $h) }
  Write-Output "  hint: these keys were removed from the json; delete their blocks from the sheet"
  exit 1
}

# ---- new keys sheet: merge only these keys, keep the json untouched otherwise ----
if ($NewKeys) {
  $updates = @{}
  $unknown = New-Object System.Collections.ArrayList
  foreach ($p in $pairs) {
    if (-not $jsonSet.Contains($p.Key)) { [void]$unknown.Add($p.Key); continue }
    $updates[$p.Key] = $p.Value
  }
  if ($unknown.Count -gt 0) {
    Write-Output 'UNKNOWN KEYS in the sheet (not present in zh_cn.json) -- json untouched'
    $unknown | Select-Object -First 20 | ForEach-Object { Write-Output ('  ? ' + $_) }
    exit 1
  }
  $changed = New-Object System.Collections.ArrayList
  foreach ($k in $updates.Keys) {
    if ($jsonValues[$k] -ne $updates[$k]) { [void]$changed.Add($k) }
  }
  Write-Output ("keys in sheet: " + $updates.Count + "   changed values: " + $changed.Count)
  $changed | Select-Object -First 40 | ForEach-Object { Write-Output ('  ~ ' + $_) }
  if ($updates.Count -eq 0) { Write-Output 'nothing to merge'; exit 0 }

  $lineRx = [regex]'^(\s*)"((?:[^"\\]|\\.)*)"(\s*:\s*)"(.*?)"(\s*,?\s*)$'
  $sb = New-Object System.Text.StringBuilder
  foreach ($ln in $jsonLines) {
    $m = $lineRx.Match($ln)
    if ($m.Success -and $updates.ContainsKey($m.Groups[2].Value)) {
      [void]$sb.Append($m.Groups[1].Value + '"' + $m.Groups[2].Value + '"' + $m.Groups[3].Value +
        '"' + (Escape-Json $updates[$m.Groups[2].Value]) + '"' + $m.Groups[5].Value)
    } else {
      [void]$sb.Append($ln)
    }
    [void]$sb.Append("`n")
  }
  $new = $sb.ToString()
  $old = ([System.IO.File]::ReadAllText($json, $enc)).Replace("`r`n", "`n")
  # Key-count guard (2026/10/2): this mode only rewrites values, never adds or removes keys.
  # If the counts differ, refuse to write -- a concurrent/full-file rewrite once silently ate keys.
  $oldCount = ([regex]::Matches([string]$old, '(?m)^\s*"')).Count
  $newCount = ([regex]::Matches([string]$new, '(?m)^\s*"')).Count
  if ($oldCount -ne $newCount) {
    Write-Output ("KEY COUNT CHANGED (" + $oldCount + " -> " + $newCount + ") -- refused, json untouched")
    exit 1
  }
  if ($DryRun) {
    if ($old -eq $new) { Write-Output 'ROUND TRIP OK (sheet + json identical)' }
    else { Write-Output 'ROUND TRIP DIFF (dry run, nothing written)' }
    exit 0
  }
  [System.IO.File]::WriteAllText($json, $new, $enc)
  Write-Output ("wrote: " + $json)
  exit 0
}

# ---- full draft: the draft must contain exactly the keys the json has ----
# Exception (2026/10/1): keys that live in the "new keys" sheet are expected to be absent from the
# full draft until the user merges them (item 240 workflow). Missing keys are tolerated only when
# every one of them is present in that sheet; anything else is still a broken draft.
$draftSet = New-Object 'System.Collections.Generic.HashSet[string]'
foreach ($p in $pairs) { [void]$draftSet.Add($p.Key) }
$missing = @($jsonKeys | Where-Object { -not $draftSet.Contains($_) })
$pending = New-Object 'System.Collections.Generic.HashSet[string]'
if (Test-Path $draftNew) {
  foreach ($m in [regex]::Matches(([System.IO.File]::ReadAllText($draftNew, $enc)).Replace("`r`n", "`n"), '(?m)^### (.+)$')) {
    [void]$pending.Add($m.Groups[1].Value.Trim())
  }
}
$unexplained = @($missing | Where-Object { -not $pending.Contains($_) })
$extra = @($pairs | ForEach-Object { $_.Key } | Where-Object { -not $jsonSet.Contains($_) } | Select-Object -Unique)
if ($unexplained.Count -gt 0 -or $extra.Count -gt 0) {
  Write-Output 'KEY MISMATCH -- draft rejected, json untouched'
  Write-Output ("  json keys: " + $jsonKeys.Count + "   draft entries: " + $pairs.Count)
  Write-Output ("  missing from draft and NOT in the new-keys sheet (" + $unexplained.Count + "):")
  $unexplained | Select-Object -First 20 | ForEach-Object { Write-Output ('    ' + $_) }
  Write-Output ("  unknown in draft (" + $extra.Count + "):")
  $extra | Select-Object -First 20 | ForEach-Object { Write-Output ('    ' + $_) }
  Write-Output '  hint: every key needs its own "### key" line; do not rename or delete those lines'
  exit 1
}
if ($missing.Count -gt 0) {
  Write-Output ("note: " + $missing.Count + " key(s) are still in the new-keys sheet, not in this draft (expected):")
  $missing | Select-Object -First 20 | ForEach-Object { Write-Output ('    pending: ' + $_) }
}

$changedFull = New-Object System.Collections.ArrayList
foreach ($p in $pairs) {
  if ($jsonValues.ContainsKey($p.Key) -and $jsonValues[$p.Key] -ne $p.Value) { [void]$changedFull.Add($p.Key) }
}
Write-Output ("changed values: " + $changedFull.Count)
$changedFull | Select-Object -First 40 | ForEach-Object { Write-Output ('  ~ ' + $_) }

$sb = New-Object System.Text.StringBuilder
[void]$sb.Append("{`n")
# Rebuild in the JSON's own key order, taking the draft's value when the draft has that key and
# keeping the JSON's current value otherwise -- those "otherwise" keys are exactly the pending
# new-keys-sheet entries, and this way they are never dropped by a full-draft apply.
$draftByKey = @{}
foreach ($p in $pairs) { $draftByKey[$p.Key] = $p.Value }
for ($k = 0; $k -lt $jsonKeys.Count; $k++) {
  $key = $jsonKeys[$k]
  $val = if ($draftByKey.ContainsKey($key)) { $draftByKey[$key] } else { $jsonValues[$key] }
  $comma = ''
  if ($k -lt ($jsonKeys.Count - 1)) { $comma = ',' }
  [void]$sb.Append('  "' + (Escape-Json $key) + '": "' + (Escape-Json $val) + '"' + $comma + "`n")
}
[void]$sb.Append("}`n")
$new = $sb.ToString()

$old = ([System.IO.File]::ReadAllText($json, $enc)).Replace("`r`n", "`n")

if ($DryRun) {
  if ($old -eq $new) {
    Write-Output 'ROUND TRIP OK (draft + json identical)'
  } else {
    Write-Output 'ROUND TRIP DIFF'
    $ol = $old.Split("`n")
    $nl = $new.Split("`n")
    $max = [Math]::Max($ol.Count, $nl.Count)
    $shown = 0
    for ($k = 0; $k -lt $max -and $shown -lt 20; $k++) {
      $a = if ($k -lt $ol.Count) { $ol[$k] } else { '<none>' }
      $b = if ($k -lt $nl.Count) { $nl[$k] } else { '<none>' }
      if ($a -ne $b) {
        $shown++
        Write-Output ("line " + ($k + 1))
        Write-Output ("  old: " + $a.Substring(0, [Math]::Min(160, $a.Length)))
        Write-Output ("  new: " + $b.Substring(0, [Math]::Min(160, $b.Length)))
      }
    }
  }
  exit 0
}

# Key-count guard (2026/10/2): the full-draft mode also only rewrites values, never adds or removes
# keys (pending new-keys-sheet entries keep their json value). Refuse the write when counts differ.
$oldCount = ([regex]::Matches([string]$old, '(?m)^\s*"')).Count
$newCount = ([regex]::Matches([string]$new, '(?m)^\s*"')).Count
if ($oldCount -ne $newCount) {
  Write-Output ("KEY COUNT CHANGED (" + $oldCount + " -> " + $newCount + ") -- refused, json untouched")
  exit 1
}

[System.IO.File]::WriteAllText($json, $new, $enc)
Write-Output ("wrote: " + $json)
