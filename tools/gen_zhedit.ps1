# gen_zhedit.ps1 -- zh_cn.json -> plain-text edit draft (UTF-8 no BOM, LF)
# Usage:
#   powershell -NoProfile -ExecutionPolicy Bypass -File tools\gen_zhedit.ps1
#       -> full draft: every key, in json order
#   powershell -NoProfile -ExecutionPolicy Bypass -File tools\gen_zhedit.ps1 -NewKeys
#       -> only the keys the full draft does not have yet (the "new keys" sheet);
#          the full draft is left untouched on purpose.
# Plain format (item 240, user 2026/10/1): one "### key" line, then the raw value text.
# No code fences, no folded lines, no separators -- the value is simply what follows.
# ASCII-only source on purpose (PowerShell 5.1 reads .ps1 as ANSI).
param(
  [switch]$NewKeys
)
$ErrorActionPreference = 'Stop'

$repo = Split-Path -Parent $PSScriptRoot
$json = Join-Path $repo 'src\main\resources\assets\mozzarella\lang\zh_cn.json'
$headerFull = Join-Path $PSScriptRoot 'zhedit_header.md'
$headerNew = Join-Path $PSScriptRoot 'zhedit_newkeys_header.md'

# Chinese file names come from code points so that this source stays pure ASCII.
$draftName = 'zh_cn-' + [char]0x7F16 + [char]0x8F91 + [char]0x7A3F + '.md'
$newName = 'zh_cn-' + [char]0x65B0 + [char]0x952E + [char]0x7A3F + '.md'
$draft = Join-Path $repo $draftName
$newDraft = Join-Path $repo $newName

$enc = New-Object System.Text.UTF8Encoding($false)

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

function Read-Entries([string]$path) {
  $rx = [regex]'^\s*"((?:[^"\\]|\\.)*)"\s*:\s*"(.*?)"\s*,?\s*$'
  $list = New-Object System.Collections.ArrayList
  foreach ($ln in [System.IO.File]::ReadAllLines($path, $enc)) {
    $m = $rx.Match($ln)
    if ($m.Success) {
      [void]$list.Add([pscustomobject]@{ Key = $m.Groups[1].Value; Raw = $m.Groups[2].Value })
    }
  }
  return $list
}

# Keys already present in a draft, read from its "### key" lines.
function Read-DraftKeys([string]$path) {
  $set = New-Object 'System.Collections.Generic.HashSet[string]'
  if (-not (Test-Path $path)) { return $set }
  foreach ($ln in [System.IO.File]::ReadAllLines($path, $enc)) {
    $m = [regex]::Match($ln, '^###\s+(\S+)\s*$')
    if ($m.Success) { [void]$set.Add($m.Groups[1].Value) }
  }
  return $set
}

function Read-Template([string]$path) {
  $text = [System.IO.File]::ReadAllText($path, $enc)
  return $text.Replace("`r`n", "`n")
}

$entries = @(Read-Entries $json)

if ($NewKeys) {
  $known = Read-DraftKeys $draft
  $todo = @($entries | Where-Object { -not $known.Contains($_.Key) })
  $headerText = Read-Template $headerNew
  $sb = New-Object System.Text.StringBuilder
  [void]$sb.Append($headerText)
  if (-not $headerText.EndsWith("`n")) { [void]$sb.Append("`n") }
  if ($todo.Count -eq 0) {
    # keep the sheet self-explanatory even when there is nothing new
    $none = '(' + [char]0x672C + [char]0x6B21 + [char]0x6CA1 + [char]0x6709 + [char]0x65B0 + [char]0x952E +
      [char]0xFF0C + [char]0x4E0B + [char]0x9762 + [char]0x7559 + [char]0x7A7A + ')'
    [void]$sb.Append("`n## " + [char]0x65B0 + [char]0x952E + "`n`n" + $none + "`n")
  } else {
    # one blank line after the section header, and exactly one blank line after every value --
    # same separator rule as the full draft (apply_zhedit strips exactly one). The old code put
    # an EXTRA leading newline before each "### key", so the parser left a trailing newline in
    # every value of the new-keys sheet (fixed 2026/10/1).
    [void]$sb.Append("`n## " + [char]0x65B0 + [char]0x952E + "`n`n")
    foreach ($e in $todo) {
      # key line, then ONE blank line (user 2026/10/2: easier to read), then the value.
      [void]$sb.Append("### " + $e.Key + "`n`n")
      [void]$sb.Append((Unescape-Json $e.Raw))
      [void]$sb.Append("`n`n")
    }
  }
  [System.IO.File]::WriteAllText($newDraft, $sb.ToString(), $enc)
  Write-Output ("json keys: " + $entries.Count + "   keys already in draft: " + $known.Count)
  Write-Output ("new keys: " + $todo.Count)
  foreach ($e in $todo) { Write-Output ("  + " + $e.Key) }
  Write-Output ("wrote: " + $newDraft)
  exit 0
}

$headerText = Read-Template $headerFull
$sb = New-Object System.Text.StringBuilder
[void]$sb.Append($headerText)
if (-not $headerText.EndsWith("`n")) { [void]$sb.Append("`n") }
[void]$sb.Append("`n")

foreach ($e in $entries) {
  # key line, then ONE blank line (user 2026/10/2: easier to read), then the value;
  # apply_zhedit strips exactly one leading and one trailing empty line, so the round trip
  # still restores every value byte for byte (including values that end with a newline).
  [void]$sb.Append("### " + $e.Key + "`n`n")
  [void]$sb.Append((Unescape-Json $e.Raw))
  [void]$sb.Append("`n`n")
}

[System.IO.File]::WriteAllText($draft, $sb.ToString(), $enc)
Write-Output ("entries: " + $entries.Count)
Write-Output ("wrote: " + $draft)
Write-Output ("lines: " + ($sb.ToString().Split("`n").Count))
