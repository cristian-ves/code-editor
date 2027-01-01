void native_read_number() {
    t1 = P + 1;
    t2 = stack[(int)t1];
    P = P + 2;
    native_read_line();
    t3 = stack[(int)P];
    P = P - 2;
    t4 = 1;
    t5 = 0;
    t6 = 0;
    t7 = 0;
L1:
    t8 = heap[(int)t3];
    if (t8 != 32) goto L2;
    t3 = t3 + 1;
    goto L1;
L2:
    if (t8 != 45) goto L3;
    t4 = -1;
    t3 = t3 + 1;
L3:
    t8 = heap[(int)t3];
    if (t8 < 48) goto L5;
    if (t8 > 57) goto L5;
    t8 = t8 - 48;
    t6 = t6 + 1;
    if (t7 > 0) goto L4;
    t5 = t5 * 10;
    t5 = t5 + t8;
    t3 = t3 + 1;
    goto L3;
L4:
    t7 = t7 * 10;
    t8 = t8 / t7;
    t5 = t5 + t8;
    t3 = t3 + 1;
    goto L3;
L5:
    if (t8 != 46) goto L6;
    if (t2 == 0) goto L8;
    if (t7 > 0) goto L8;
    t7 = 1;
    t3 = t3 + 1;
    goto L3;
L6:
    if (t8 != 32) goto L7;
    t3 = t3 + 1;
    t8 = heap[(int)t3];
    goto L6;
L7:
    if (t8 != -1) goto L8;
    if (t6 == 0) goto L8;
    t5 = t5 * t4;
    if (t2 == 1) goto L9;
    if (t5 > 2147483647) goto L8;
    if (t5 < -2147483648.0) goto L8;
L9:
    stack[(int)P] = t5;
    return;
L8:
    native_error_input();
    return;
}
