void native_compare_strings() {
    t1 = P + 1;
    t2 = stack[(int)t1];
    t1 = P + 2;
    t3 = stack[(int)t1];
    if (t2 == t3) goto L2;
    if (t2 == 0) goto L3;
    if (t3 == 0) goto L3;
L1:
    t4 = heap[(int)t2];
    t5 = heap[(int)t3];
    if (t4 != t5) goto L3;
    if (t4 == -1) goto L2;
    t2 = t2 + 1;
    t3 = t3 + 1;
    goto L1;
L2:
    stack[(int)P] = 1;
    return;
L3:
    stack[(int)P] = 0;
    return;
}
