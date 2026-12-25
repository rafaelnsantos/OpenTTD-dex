#include <lzma.h>
#include <stdio.h>
#include <string.h>

int main(int argc, char **argv)
{
    if (argc != 2) {
        fprintf(stderr, "Usage: %s <OTTX savegame>\n", argv[0]);
        return 1;
    }

    FILE *file = fopen(argv[1], "rb");
    if (file == NULL) {
        perror("Opening savegame");
        return 1;
    }
    unsigned char header[8];
    if (fread(header, 1, sizeof(header), file) != sizeof(header) || memcmp(header, "OTTX", 4) != 0) {
        fprintf(stderr, "Not an OTTX savegame\n");
        fclose(file);
        return 1;
    }

    lzma_stream stream = LZMA_STREAM_INIT;
    if (lzma_auto_decoder(&stream, 1 << 28, 0) != LZMA_OK) {
        fprintf(stderr, "Cannot initialize LZMA decoder\n");
        fclose(file);
        return 1;
    }
    unsigned char input[8192], output[8192];
    lzma_ret result = LZMA_OK;
    while (result == LZMA_OK) {
        if (stream.avail_in == 0) {
            stream.next_in = input;
            stream.avail_in = fread(input, 1, sizeof(input), file);
            if (ferror(file)) break;
        }
        stream.next_out = output;
        stream.avail_out = sizeof(output);
        result = lzma_code(&stream, feof(file) ? LZMA_FINISH : LZMA_RUN);
    }
    int ok = result == LZMA_STREAM_END && stream.total_out > 0 && !ferror(file);
    lzma_end(&stream);
    fclose(file);
    if (!ok) {
        fprintf(stderr, "Failed to decode OTTX savegame (%d)\n", result);
        return 1;
    }
    puts("OTTX savegame decompressed");
    return 0;
}
