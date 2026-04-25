$files = Get-ChildItem -Path d:\hireconnect-workspace\hireconnect-job-portal -Recurse -Filter "JwtAuthenticationFilter.java"

$oldContent = '(?s)String authHeader = request\.getHeader\([^;]+\);\s*if \(authHeader == null \|\| !authHeader\.startsWith\("Bearer "\)\) \{\s*filterChain\.doFilter\(request, response\);\s*return;\s*\}\s*try \{\s*String token = authHeader\.substring\(7\);'

$newContent = "String token = null;
        String authHeader = request.getHeader(org.springframework.http.HttpHeaders.AUTHORIZATION);

        if (authHeader != null && authHeader.startsWith(`"Bearer `")) {
            token = authHeader.substring(7);
        } else if (request.getCookies() != null) {
            for (jakarta.servlet.http.Cookie cookie : request.getCookies()) {
                if (`"access_token`".equals(cookie.getName())) {
                    token = cookie.getValue();
                    break;
                }
            }
        }

        if (token == null || token.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
"

foreach ($f in $files) {
    if ($f.FullName -match "api-gateway|auth-service") { continue }
    $content = Get-Content $f.FullName -Raw
    if ($content -match $oldContent) {
        $content = $content -replace $oldContent, $newContent
        Set-Content -Path $f.FullName -Value $content
        Write-Output "Updated $($f.Name) in $($f.Directory.Name)"
    } else {
        Write-Output "No match in $($f.Name) in $($f.Directory.Name)"
    }
}
