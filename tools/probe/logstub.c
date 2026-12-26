#include <stdarg.h>
#include <stdio.h>
int __android_log_print(int p, const char *t, const char *f, ...) { va_list a; va_start(a, f); int r = vfprintf(stderr, f, a); va_end(a); return r; }
int __android_log_write(int p, const char *t, const char *m) { return fprintf(stderr, "%s\n", m); }
void *dlopen(const char *n, int f) { return 0; }
void *dlsym(void *h, const char *n) { return 0; }
int dlclose(void *h) { return 0; }
char *dlerror(void) { return "stub"; }
