# parallel-downloader

Downloads a file in parallel chunks using HTTP GET range requests.

## Build

```
./gradlew shadowJar
```

Produces shadow jar at `build/libs/parallel-downloader-1.0-all.jar`.

## Run

```
java -jar build/libs/parallel-downloader-1.0-all.jar --url <url> --output <path> [--chunk-size <bytes>] [--threads <n>]
```

**Examples:**

```
java -jar build/libs/parallel-downloader-1.0-all.jar --url https://example.com/file.bin --output ./output.bin
java -jar build/libs/parallel-downloader-1.0-all.jar --url http://localhost:8080/my-file.png --output ./my-file.png --chunk-size 51200 --threads 8
```

By default: chunk size = 50 KiB, threads = available CPU cores

## Test

```
./gradlew test
```
