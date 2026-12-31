void native_read_char() {
    P = P + 1;
    native_read_line();
    t1 = stack[(int)P];
    P = P - 1;
    t2 = heap[(int)t1];
    if (t2 != -1) goto L1;
    native_error_input();
L1:
    t3 = 0;
    if (t2 < 192) goto L3;
    t3 = 1;
    t2 = t2 - 192;
    if (t2 < 32) goto L2;
    t3 = 2;
    t2 = t2 - 32;
    if (t2 < 16) goto L2;
    t3 = 3;
    t2 = t2 - 16;
L2:
    if (t3 == 0) goto L3;
    t1 = t1 + 1;
    t4 = heap[(int)t1];
    t4 = t4 - 128;
    t2 = t2 * 64;
    t2 = t2 + t4;
    t3 = t3 - 1;
    goto L2;
L3:
    stack[(int)P] = t2;
    return;
}
