#include <stdint.h>
#include <string.h>

double calculate(int32_t a, double b, float c) {
    return a + b * c;
}

int64_t identity64(int64_t value) {
    return value;
}

float half(float value) {
    return value / 2.0f;
}

int64_t ascii_length(const char *text) {
    return (int64_t)strlen(text);
}

static int32_t stored;

void store_value(int32_t value) {
    stored = value;
}

int32_t read_value(void) {
    return stored;
}
