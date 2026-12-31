void native_read_line() {
    stack[(int)P] = H;
    t1 = P + 2;
L1:
    t2 = getchar();
    if (t2 == 10) goto L2;
    if (t2 == -1) goto L2;
    if (t2 == 13) goto L1;
    stack[(int)t1] = t2;
    P = P + 1;
    native_put();
    P = P - 1;
    goto L1;
L2:
    stack[(int)t1] = -1;
    P = P + 1;
    native_put();
    P = P - 1;
    return;
}
