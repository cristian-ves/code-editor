void native_append_string() {
    t1 = P + 1;
    t2 = stack[(int)t1];
    t3 = P + 3;
    if (t2 != 0) goto L1;
    stack[(int)t3] = 110;
    P = P + 2;
    native_put();
    P = P - 2;
    stack[(int)t3] = 117;
    P = P + 2;
    native_put();
    P = P - 2;
    stack[(int)t3] = 108;
    P = P + 2;
    native_put();
    P = P - 2;
    stack[(int)t3] = 108;
    P = P + 2;
    native_put();
    P = P - 2;
    return;
L1:
    t4 = heap[(int)t2];
    if (t4 == -1) goto L2;
    stack[(int)t3] = t4;
    P = P + 2;
    native_put();
    P = P - 2;
    t2 = t2 + 1;
    goto L1;
L2:
    return;
}
