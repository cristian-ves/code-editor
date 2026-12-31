void native_print_float() {
    t1 = P + 1;
    t2 = stack[(int)t1];
    if (t2 >= 0) goto L1;
    printf("%c", 45);
    t2 = -t2;
L1:
    t3 = (int)t2;
    t4 = t2 - t3;
    t4 = t4 * 10000;
    t4 = t4 + 0.5f;
    t4 = (int)t4;
    if (t4 < 10000) goto L2;
    t3 = t3 + 1;
    t4 = 0;
L2:
    printf("%d", (int)t3);
    printf("%c", 46);
    t5 = 1000;
L3:
    t6 = (int)t4 / (int)t5;
    printf("%d", (int)t6);
    t4 = (int)t4 % (int)t5;
    t5 = t5 / 10;
    if (t4 > 0) goto L3;
    return;
}
