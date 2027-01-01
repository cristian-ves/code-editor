void native_truncate() {
    t1 = P + 1;
    t2 = stack[(int)t1];
    t3 = 1;
    if (t2 >= 0) goto L1;
    t3 = -1;
    t2 = -t2;
L1:
    if (t2 >= 4503599627370496.0) goto L2;
    t4 = t2 / 2097152;
    t4 = (int)t4;
    t4 = t4 * 2097152;
    t5 = t2 - t4;
    t5 = (int)t5;
    t2 = t4 + t5;
L2:
    t2 = t2 * t3;
    stack[(int)P] = t2;
    return;
}
