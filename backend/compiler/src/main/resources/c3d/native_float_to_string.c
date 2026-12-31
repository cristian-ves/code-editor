void native_float_to_string() {
    stack[(int)P] = H;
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
    t4 = (int)t2;
    t5 = t2 - t4;
    t5 = t5 * 10000;
    t5 = t5 + 0.5f;
    t5 = (int)t5;
    if (t5 < 10000) goto L2;
    t4 = t4 + 1;
    t5 = 0;
L2:
    stack[(int)t3] = t4;
    P = P + 2;
    native_append_int();
    P = P - 2;
    stack[(int)t3] = 46;
    P = P + 2;
    native_put();
    P = P - 2;
    t6 = 1000;
L3:
    t7 = (int)t5 / (int)t6;
    t7 = t7 + 48;
    stack[(int)t3] = t7;
    P = P + 2;
    native_put();
    P = P - 2;
    t5 = (int)t5 % (int)t6;
    t6 = t6 / 10;
    if (t5 > 0) goto L3;
    stack[(int)t3] = -1;
    P = P + 2;
    native_put();
    P = P - 2;
    return;
}
