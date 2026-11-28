#!/usr/bin/env bash
set -euo pipefail

cd -- "$(dirname -- "${BASH_SOURCE[0]}")"

if [[ ${1:-} == --help ]]; then
    echo "Usage: ./setup.sh [group-id] [plugin-name]"
    echo "Example: ./setup.sh com.github.yourname Example"
    echo "Base package: com.github.yourname.example (group + lowercase plugin name)."
    echo "Moves production/test packages and renames commands, permissions, and help branding."
    echo "Omit arguments to choose values interactively. Requires Bash 4+ and GNU sed."
    exit 0
fi
if (( $# > 2 )); then
    echo "Usage: ./setup.sh [group-id] [plugin-name]" >&2
    exit 1
fi

for file in build.gradle.kts settings.gradle.kts src/main/resources/paper-plugin.yml; do
    if [[ ! -f $file || ! -w $file ]]; then
        echo "Error: Missing or unwritable $file; nothing changed." >&2
        exit 1
    fi
done

old_group=$(sed -n 's/^group = "\([^"]*\)"/\1/p' build.gradle.kts)
old_name=$(sed -n 's/^name: //p' src/main/resources/paper-plugin.yml)
case "$old_name" in
    \'*\'|\"*\") old_name=${old_name:1:${#old_name}-2} ;;
esac
old_base=$(sed -n 's/^main: \(.*\)\.[^.]*$/\1/p' src/main/resources/paper-plugin.yml)
old_main=$(sed -n 's/^main: .*\.//p' src/main/resources/paper-plugin.yml)
old_loader=$(sed -n 's/^loader: .*\.//p' src/main/resources/paper-plugin.yml)

if [[ -z $old_group || -z $old_name || -z $old_base || -z $old_main || -z $old_loader ]]; then
    echo "Error: Could not read the current group, plugin name, main, or loader." >&2
    exit 1
fi

group=${1:-}
name=${2:-}
if [[ -z $group ]]; then
    read -r -p "Gradle group (base package = group + lowercase plugin name) [$old_group]: " group
    group=${group:-$old_group}
fi
if [[ -z $name ]]; then
    read -r -p "Plugin name (e.g. Example) [$old_name]: " name
    name=${name:-$old_name}
fi

if [[ ! $group =~ ^[a-z_][a-z0-9_]*(\.[a-z_][a-z0-9_]*)*$ || ! $name =~ ^[A-Z][A-Za-z0-9]*$ ]]; then
    echo "Error: Use a lowercase Java package (com.github.yourname) and a name like Example." >&2
    exit 1
fi
command=${name,,}
base="$group.$command"
IFS='.' read -r -a package_parts <<< "$base"
for part in "${package_parts[@]}"; do
    case "$part" in
        abstract|assert|boolean|break|byte|case|catch|char|class|const|continue|default|do|double|else|enum|extends|final|finally|float|for|goto|if|implements|import|instanceof|int|interface|long|native|new|package|private|protected|public|return|short|static|strictfp|super|switch|synchronized|this|throw|throws|transient|try|void|volatile|while|true|false|null|_)
            echo "Error: '$part' cannot be a Java package segment." >&2
            exit 1
            ;;
    esac
done

main="${name}Plugin"
loader="${name}PluginLoader"
old_dir="src/main/java/${old_base//.//}"
for class in "$old_main" "$old_loader"; do
    if [[ ! -f "$old_dir/$class.java" ]]; then
        echo "Error: Missing $old_dir/$class.java; nothing changed." >&2
        exit 1
    fi
done

# Plan source moves from package declarations, including test subpackages.
sources=()
targets=()
declare -A planned_targets=()
while IFS= read -r -d '' file; do
    package=$(sed -n 's/^package \([^;]*\);$/\1/p' "$file")
    if [[ $package != "$old_base" && $package != "$old_base".* ]]; then
        continue
    fi
    package="$base${package#"$old_base"}"
    filename=${file##*/}
    case "$filename" in
        "$old_main.java") filename="$main.java" ;;
        "$old_loader.java") filename="$loader.java" ;;
    esac
    source_root=${file%%/java/*}/java
    target="$source_root/${package//.//}/$filename"
    if [[ ( $file != "$target" && -e $target ) || -n ${planned_targets[$target]:-} ]]; then
        echo "Error: $target already exists or has multiple sources; nothing changed." >&2
        exit 1
    fi
    planned_targets[$target]=1
    sources+=("$file")
    targets+=("$target")
done < <(find src/main/java src/test/java -type f -name '*.java' -print0)

# Check every file before making any changes.
files=()
while IFS= read -r -d '' file; do
    if [[ ! -w $file ]]; then
        echo "Error: Unwritable $file; nothing changed." >&2
        exit 1
    fi
    files+=("$file")
done < <(find src -type f \( -name '*.java' -o -name '*.yml' -o -name '*.yaml' \) -print0)

escaped_base=${old_base//./\\.}
old_command=${old_name,,}
for file in "${files[@]}"; do
    sed -i \
        -e "s/\(^\|[^[:alnum:]_$.]\)${escaped_base}\b/\1$base/g" \
        -e "s/\b${old_main}\b/$main/g" \
        -e "s/\b${old_loader}\b/$loader/g" \
        -e "s/\"${old_command}\([\". ]\)/\"$command\1/g" \
        -e "s@/${old_command}\b@/$command@g" \
        -e "s/\b${old_name} —/$name —/g" \
        "$file"
done

sed -i "s/^group = .*/group = \"$group\"/" build.gradle.kts
sed -i "s/^rootProject.name = .*/rootProject.name = \"$name\"/" settings.gradle.kts
sed -i "s/^name: .*/name: '$name'/" src/main/resources/paper-plugin.yml

for i in "${!sources[@]}"; do
    if [[ ${sources[$i]} != "${targets[$i]}" ]]; then
        mkdir -p -- "$(dirname -- "${targets[$i]}")"
        mv -- "${sources[$i]}" "${targets[$i]}"
    fi
done
for source in "${sources[@]}"; do
    # Remove only empty old directories, never remaining source files.
    rmdir -p -- "$(dirname -- "$source")" 2>/dev/null || true
done

echo "Configured $name: $base.$main (loader: $base.$loader)."
echo "Gradle group: $group; command: /$command; permission: $command.admin."
echo "Run ./gradlew build to verify the project."
