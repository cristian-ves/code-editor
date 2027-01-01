void native_to_int() {
    t1 = P + 1;
    t2 = stack[(int)t1];
    if (t2 < 2147483647) goto L1;
    t2 = 2147483647;
L1:
    if (t2 > -2147483648.0) goto L2;
    t2 = -2147483648.0;
L2:
    t2 = (int)t2;
    stack[(int)P] = t2;
    return;
}
