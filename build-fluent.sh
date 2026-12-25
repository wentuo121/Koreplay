#!/bin/bash
set -o pipefail
cd ~/workspace/feiplay-tv-fluent
export JAVA_HOME=$HOME/workspace/toolchain/jdk-21
export ANDROID_HOME=$HOME/workspace/toolchain/android-sdk
export TMPDIR=$HOME/workspace/toolchain/tmp-fluent
mkdir -p $TMPDIR
export http_proxy=http://[::1]:18081 https_proxy=http://[::1]:18081 HTTP_PROXY=http://[::1]:18081 HTTPS_PROXY=http://[::1]:18081; unset ALL_PROXY all_proxy; export PIP_CERT=/run/hatch/egress-tls/ca-bundle.pem
export LANG=C.UTF-8 LC_ALL=C.UTF-8; export JAVA_TOOL_OPTIONS="-Dsun.jnu.encoding=UTF-8 -Dfile.encoding=UTF-8 -Djava.net.preferIPv6Addresses=true -Djava.io.tmpdir=$TMPDIR -Djavax.net.ssl.trustStore=$HOME/workspace/toolchain/cacerts -Djavax.net.ssl.trustStorePassword=changeit"
export GRADLE_OPTS="-XX:-UsePerfData -Xms64m -Xmx1024m -Djava.net.preferIPv6Addresses=true -Djava.io.tmpdir=$TMPDIR"
export GRADLE_USER_HOME=$HOME/workspace/toolchain/gradle-home-fluent
$HOME/workspace/toolchain/gradle-9.6.0/bin/gradle --no-daemon -I $HOME/workspace/toolchain/init2.gradle :app-mobile:assembleUniversalDebug -PpythonExe=$HOME/workspace/toolchain/python310/bin/python3 --console=plain --max-workers=1 --offline -Dkotlin.compiler.execution.strategy=in-process -x :pyramid:installUniversalDebugPythonRequirements "$@"
