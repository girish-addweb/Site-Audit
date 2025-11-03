@echo off
setlocal enabledelayedexpansion

echo ==========================================================
echo     🚀 ENHANCED SITE AUDIT SUITE v2.1 🚀
echo ==========================================================
echo        FAIL-ONLY REPORTING - Advanced Analysis
echo ==========================================================

REM Check if Java is installed
java -version >nul 2>&1
if %errorlevel% neq 0 (
    echo ❌ ERROR: Java is not installed or not in PATH
    echo.
    echo 📥 SOLUTION:
    echo 1. Download Java 11+ from: https://adoptium.net/
    echo 2. Install Java and restart your computer
    echo 3. Run this script again
    echo.
    pause
    exit /b 1
)

echo ✅ Java found

REM Check if Maven is installed
mvn --version >nul 2>&1
if %errorlevel% neq 0 (
    echo ⚠️  Maven not found - setting up automatically...

    if not exist "maven" mkdir maven

    if not exist "maven\apache-maven-3.9.5-bin.zip" (
        echo 📥 Downloading Apache Maven 3.9.5...
        powershell -Command "try { Invoke-WebRequest -Uri 'https://archive.apache.org/dist/maven/maven-3/3.9.5/binaries/apache-maven-3.9.5-bin.zip' -OutFile 'maven\apache-maven-3.9.5-bin.zip' -UseBasicParsing } catch { exit 1 }"

        if %errorlevel% neq 0 (
            echo ❌ Automatic Maven download failed
            echo.
            echo 📥 MANUAL SOLUTION:
            echo 1. Download Maven from: https://maven.apache.org/download.cgi
            echo 2. Extract to C:\apache-maven-3.9.5
            echo 3. Add C:\apache-maven-3.9.5\bin to your PATH
            echo 4. Restart computer and run this script again
            echo.
            pause
            exit /b 1
        )
    )

    if not exist "maven\apache-maven-3.9.5" (
        echo 📂 Extracting Maven...
        powershell -Command "Expand-Archive -Path 'maven\apache-maven-3.9.5-bin.zip' -DestinationPath 'maven\' -Force"

        if %errorlevel% neq 0 (
            echo ❌ Failed to extract Maven
            pause
            exit /b 1
        )
    )

    set "MAVEN_HOME=%CD%\maven\apache-maven-3.9.5"
    set "PATH=!MAVEN_HOME!\bin;!PATH!"

    echo ✅ Maven ready
) else (
    echo ✅ Maven found
)

REM Check ChromeDriver
if not exist "chromedriver.exe" (
    echo ❌ ERROR: chromedriver.exe not found
    echo.
    echo 📥 REQUIRED SETUP:
    echo 1. Open Chrome → chrome://version/
    echo 2. Note your Chrome version
    echo 3. Download matching ChromeDriver: https://chromedriver.chromium.org/
    echo 4. Extract chromedriver.exe to this folder
    echo 5. Run this script again
    echo.
    echo ⚠️  The enhanced suite requires ChromeDriver for browser automation
    echo.
    pause
    exit /b 1
)

echo ✅ ChromeDriver found

REM Build if needed
if not exist "target\SiteAutomationSuite-2.1-ENHANCED-jar-with-dependencies.jar" (
    echo.
    echo 🔨 Building Enhanced Suite (first time setup)...
    echo ⏳ Downloading enhanced dependencies (may take 3-4 minutes)...
    echo.

    mvn clean package -q
    if %errorlevel% neq 0 (
        echo ❌ Build failed
        echo.
        echo 🔧 TROUBLESHOOTING:
        echo 1. Check internet connection
        echo 2. Try: mvn clean package
        echo 3. Check if antivirus is blocking Maven
        echo.
        pause
        exit /b 1
    )
    echo ✅ Enhanced suite build successful
) else (
    echo ✅ Enhanced suite ready
)

REM Create reports and outputs directories
if not exist "outputs" mkdir outputs
if not exist "reports" mkdir reports

REM Display enhanced features
echo.
echo 🎯 ENHANCED FEATURES v2.1:
echo   💡 FAIL-ONLY REPORTING - Only shows issues that need attention
echo   🔍 Advanced SEO Analysis - 15+ comprehensive checks
echo   🚨 Detailed Console Errors - Source tracking & categorization  
echo   💔 Enhanced Broken Links - Retry logic & failure analysis
echo   🎨 Typography Issues - Accessibility & consistency analysis
echo   🛡️  Security Violations - CSP policy violation tracking
echo.

REM Run the enhanced application
echo 🚀 Launching Enhanced Site Audit Suite v2.1...
echo 📊 FAIL-ONLY reports will be saved to outputs/ and reports/ folders
echo.

java -Xmx4g -jar target\SiteAutomationSuite-2.1-ENHANCED-jar-with-dependencies.jar

echo.
echo ✅ Enhanced site audit completed!
echo.
echo 📁 FAIL-ONLY REPORTS GENERATED:
echo    📊 Issue reports: outputs\ folder (only problems found)
echo    📈 Enhanced ExtentReports: reports\ folder (interactive analysis)
echo.
echo 💡 TIP: Empty reports mean no issues found - that's perfect!
echo 🎯 Focus on CRITICAL and HIGH severity issues first
echo.
pause
