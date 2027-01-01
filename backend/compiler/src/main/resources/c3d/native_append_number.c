void native_append_number() {
    t1 = P + 1;
    t2 = stack[(int)t1];
    t3 = P + 3;
    if (t2 >= 0) goto L1;
    stack[(int)t3] = 45;
    P = P + 2;
    native_put();
    P = P - 2;
    t2 = -t2;
L1:
    t4 = 1;
L2:
    t5 = t2 / t4;
    if (t5 < 10) goto L3;
    t4 = t4 * 10;
    goto L2;
L3:
    t5 = t2 / t4;
    t5 = (int)t5;
    if (t5 < 10) goto L4;
    t5 = 9;
L4:
    t6 = t5 + 48;
    stack[(int)t3] = t6;
    P = P + 2;
    native_put();
    P = P - 2;
    t5 = t5 * t4;
    t2 = t2 - t5;
    t4 = t4 / 10;
    if (t4 >= 1) goto L3;
    return;
}
