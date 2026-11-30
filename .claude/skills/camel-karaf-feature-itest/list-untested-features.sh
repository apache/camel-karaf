#!/usr/bin/env bash
#
# Licensed to the Apache Software Foundation (ASF) under one or more
# contributor license agreements.  See the NOTICE file distributed with
# this work for additional information regarding copyright ownership.
# The ASF licenses this file to You under the Apache License, Version 2.0
# (the "License"); you may not use this file except in compliance with
# the License.  You may obtain a copy of the License at
#
#      http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
#
# Lists the camel-* Karaf features declared in camel-features.xml that are not
# exercised by any integration test under tests/features.
#
# A feature counts as "tested" when it is the name of a test module, is derived
# from an ITest class name (CamelFooBarITest -> camel-foo-bar), or is quoted as
# a string in a test source (getCamelFeatureName(), additionalRequiredFeatures).
#
# Usage: list-untested-features.sh [--tested]
#   --tested   print the tested features instead of the untested ones

set -euo pipefail
export LC_ALL=C

ROOT="$(git -C "$(dirname "$0")" rev-parse --show-toplevel)"
FEATURES_XML="$ROOT/features/src/main/feature/camel-features.xml"
TESTS_DIR="$ROOT/tests/features"

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

grep -oE "<feature name=['\"]camel-[^'\"]+" "$FEATURES_XML" \
    | sed -E "s/.*name=['\"]//" | sort -u > "$TMP/features"

{
    find "$TESTS_DIR" -mindepth 1 -maxdepth 1 -type d -name 'camel-*' -exec basename {} \;
    grep -rhoE 'Camel[A-Z][A-Za-z0-9]*ITest' --include='*.java' --exclude-dir=target "$TESTS_DIR" \
        | sed -E 's/ITest$//; s/([a-z0-9])([A-Z])/\1-\2/g' | tr '[:upper:]' '[:lower:]'
    grep -rhoE '"camel-[a-z0-9-]+"' --include='*.java' --exclude-dir=target "$TESTS_DIR" | tr -d '"'
} | sort -u > "$TMP/tested"

if [[ "${1:-}" == "--tested" ]]; then
    comm -12 "$TMP/features" "$TMP/tested"
else
    comm -23 "$TMP/features" "$TMP/tested"
fi
