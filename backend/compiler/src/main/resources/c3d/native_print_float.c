void native_print_float() {
    t1 = P + 1;
    t2 = stack[(int)t1];
    if (t2 >= 0) goto L1;
    printf("%c", 45);
    t2 = -t2;
L1:
    if (t2 <= 1.0e300) goto L2;
    printf("inf");
    return;
L2:
    t1 = P + 3;
    stack[(int)t1] = t2;
    P = P + 2;
    native_truncate();
    t3 = stack[(int)P];
    P = P - 2;
    t4 = t2 - t3;
    t4 = t4 * 10000;
    t4 = t4 + 0.5;
    t4 = (int)t4;
    if (t4 < 10000) goto L3;
    t3 = t3 + 1;
    t4 = 0;
L3:
    t5 = 1;
L4:
    t6 = t3 / t5;
    if (t6 < 10) goto L5;
    t5 = t5 * 10;
    goto L4;
L5:
    t6 = t3 / t5;
    t6 = (int)t6;
    if (t6 < 10) goto L6;
    t6 = 9;
L6:
    printf("%d", (int)t6);
    t6 = t6 * t5;
    t3 = t3 - t6;
    t5 = t5 / 10;
    if (t5 >= 1) goto L5;
    printf("%c", 46);
    t5 = 1000;
L7:
    t6 = (int)t4 / (int)t5;
    printf("%d", (int)t6);
    t4 = (int)t4 % (int)t5;
    t5 = t5 / 10;
    if (t4 > 0) goto L7;
    return;
}
