void native_char_to_string() {
    stack[(int)P] = H;
    t1 = P + 1;
    t2 = stack[(int)t1];
    t4 = P + 3;
    if (t2 >= 128) goto L1;
    stack[(int)t4] = t2;
    P = P + 2;
    native_put();
    P = P - 2;
    goto L5;
L1:
    if (t2 >= 2048) goto L2;
    t3 = (int)t2 / 64;
    t3 = t3 + 192;
    stack[(int)t4] = t3;
    P = P + 2;
    native_put();
    P = P - 2;
    goto L4;
L2:
    if (t2 >= 65536) goto L3;
    t3 = (int)t2 / 4096;
    t3 = t3 + 224;
    stack[(int)t4] = t3;
    P = P + 2;
    native_put();
    P = P - 2;
    t3 = (int)t2 / 64;
    t3 = (int)t3 % 64;
    t3 = t3 + 128;
    stack[(int)t4] = t3;
    P = P + 2;
    native_put();
    P = P - 2;
    goto L4;
L3:
    t3 = (int)t2 / 262144;
    t3 = t3 + 240;
    stack[(int)t4] = t3;
    P = P + 2;
    native_put();
    P = P - 2;
    t3 = (int)t2 / 4096;
    t3 = (int)t3 % 64;
    t3 = t3 + 128;
    stack[(int)t4] = t3;
    P = P + 2;
    native_put();
    P = P - 2;
    t3 = (int)t2 / 64;
    t3 = (int)t3 % 64;
    t3 = t3 + 128;
    stack[(int)t4] = t3;
    P = P + 2;
    native_put();
    P = P - 2;
L4:
    t3 = (int)t2 % 64;
    t3 = t3 + 128;
    stack[(int)t4] = t3;
    P = P + 2;
    native_put();
    P = P - 2;
L5:
    stack[(int)t4] = -1;
    P = P + 2;
    native_put();
    P = P - 2;
    return;
}
