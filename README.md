# parallel-downloader

Downloads a file in parallel chunks using HTTP range requests.

## Build

```
./gradlew build
```

## Run

```
./gradlew run --args="<url> <output-path> [chunk-size (in bytes)] [num-threads]"
```

**Examples:**

```
./gradlew run --args="https://example.com/file.bin ./output.bin"
./gradlew run --args="https://example.com/file.bin ./output.bin 524288 8"
```

By default: chunk size = 1 MiB, threads = available CPU cores

## Test

```
./gradlew test
```
