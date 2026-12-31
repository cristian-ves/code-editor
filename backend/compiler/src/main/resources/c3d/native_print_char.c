void native_print_char() {
    t1 = P + 1;
    t2 = stack[(int)t1];
    if (t2 >= 128) goto L1;
    printf("%c", (int)t2);
    return;
L1:
    if (t2 >= 2048) goto L2;
    t3 = (int)t2 / 64;
    t3 = t3 + 192;
    printf("%c", (int)t3);
    goto L4;
L2:
    if (t2 >= 65536) goto L3;
    t3 = (int)t2 / 4096;
    t3 = t3 + 224;
    printf("%c", (int)t3);
    t3 = (int)t2 / 64;
    t3 = (int)t3 % 64;
    t3 = t3 + 128;
    printf("%c", (int)t3);
    goto L4;
L3:
    t3 = (int)t2 / 262144;
    t3 = t3 + 240;
    printf("%c", (int)t3);
    t3 = (int)t2 / 4096;
    t3 = (int)t3 % 64;
    t3 = t3 + 128;
    printf("%c", (int)t3);
    t3 = (int)t2 / 64;
    t3 = (int)t3 % 64;
    t3 = t3 + 128;
    printf("%c", (int)t3);
L4:
    t3 = (int)t2 % 64;
    t3 = t3 + 128;
    printf("%c", (int)t3);
    return;
}
