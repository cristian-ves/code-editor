void native_concat() {
    stack[(int)P] = H;
    t1 = P + 1;
    t2 = stack[(int)t1];
    t3 = P + 4;
    stack[(int)t3] = t2;
    P = P + 3;
    native_append_string();
    P = P - 3;
    t1 = P + 2;
    t2 = stack[(int)t1];
    stack[(int)t3] = t2;
    P = P + 3;
    native_append_string();
    P = P - 3;
    stack[(int)t3] = -1;
    P = P + 3;
    native_put();
    P = P - 3;
    return;
}
