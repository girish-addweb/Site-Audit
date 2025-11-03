#!/bin/bash

echo "=========================================================="
echo "     🚀 ENHANCED SITE AUDIT SUITE v2.1 🚀               "
echo "=========================================================="
echo "       FAIL-ONLY REPORTING - Advanced Analysis          "
echo "=========================================================="

# Check Java
if ! command -v java &> /dev/null; then
    echo "❌ ERROR: Java is not installed"
    echo ""
    echo "📥 SOLUTION:"
    echo "1. Install Java 11+: sudo apt install openjdk-11-jdk"
    echo "2. Or download from: https://adoptium.net/"
    exit 1
fi

echo "✅ Java found"

# Check Maven
if ! command -v mvn &> /dev/null; then
    echo "⚠️  Maven not found - attempting installation..."

    # Try to install Maven on Ubuntu/Debian
    if command -v apt-get &> /dev/null; then
        echo "📥 Installing Maven via apt..."
        sudo apt-get update && sudo apt-get install -y maven
    elif command -v yum &> /dev/null; then
        echo "📥 Installing Maven via yum..."
        sudo yum install -y maven
    else
        echo "❌ Could not install Maven automatically"
        echo ""
        echo "📥 MANUAL INSTALLATION:"
        echo "1. Download from: https://maven.apache.org/download.cgi"
        echo "2. Extract and add to PATH"
        exit 1
    fi
fi

echo "✅ Maven ready"

# Check ChromeDriver
if [ ! -f "chromedriver" ]; then
    echo "❌ ERROR: chromedriver not found"
    echo ""
    echo "📥 REQUIRED SETUP:"
    echo "1. Open Chrome → chrome://version/"
    echo "2. Download matching ChromeDriver: https://chromedriver.chromium.org/"
    echo "3. Extract chromedriver to this folder"
    echo "4. Run: chmod +x chromedriver"
    echo ""
    echo "⚠️  The enhanced suite requires ChromeDriver for browser automation"
    exit 1
fi

# Make ChromeDriver executable
chmod +x chromedriver
echo "✅ ChromeDriver ready"

# Build if needed
if [ ! -f "target/SiteAutomationSuite-2.1-ENHANCED-jar-with-dependencies.jar" ]; then
    echo ""
    echo "🔨 Building Enhanced Suite (first time setup)..."
    echo "⏳ Downloading enhanced dependencies (may take 3-4 minutes)..."
    echo ""

    mvn clean package -q
    if [ $? -ne 0 ]; then
        echo "❌ Build failed"
        echo ""
        echo "🔧 Try: mvn clean package"
        exit 1
    fi
    echo "✅ Enhanced suite build successful"
else
    echo "✅ Enhanced suite ready"
fi

# Create directories
mkdir -p outputs reports

# Display enhanced features
echo ""
echo "🎯 ENHANCED FEATURES v2.1:"
echo "  💡 FAIL-ONLY REPORTING - Only shows issues that need attention"
echo "  🔍 Advanced SEO Analysis - 15+ comprehensive checks"
echo "  🚨 Detailed Console Errors - Source tracking & categorization"
echo "  💔 Enhanced Broken Links - Retry logic & failure analysis"
echo "  🎨 Typography Issues - Accessibility & consistency analysis"
echo "  🛡️  Security Violations - CSP policy violation tracking"
echo ""

# Run application
echo "🚀 Launching Enhanced Site Audit Suite v2.1..."
echo "📊 FAIL-ONLY reports will be saved to outputs/ and reports/ folders"
echo ""

java -Xmx4g -jar target/SiteAutomationSuite-2.1-ENHANCED-jar-with-dependencies.jar

echo ""
echo "✅ Enhanced site audit completed!"
echo ""
echo "📁 FAIL-ONLY REPORTS GENERATED:"
echo "   📊 Issue reports: outputs/ folder (only problems found)"
echo "   📈 Enhanced ExtentReports: reports/ folder (interactive analysis)"
echo ""
echo "💡 TIP: Empty reports mean no issues found - that's perfect!"
echo "🎯 Focus on CRITICAL and HIGH severity issues first"
echo ""
