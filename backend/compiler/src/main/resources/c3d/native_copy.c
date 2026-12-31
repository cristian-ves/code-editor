void native_copy() {
    t1 = P + 1;
    t2 = stack[(int)t1];
    t1 = P + 2;
    t3 = stack[(int)t1];
    t1 = P + 3;
    t4 = stack[(int)t1];
L1:
    if (t4 <= 0) goto L2;
    t5 = heap[(int)t3];
    heap[(int)t2] = t5;
    t2 = t2 + 1;
    t3 = t3 + 1;
    t4 = t4 - 1;
    goto L1;
L2:
    return;
}
