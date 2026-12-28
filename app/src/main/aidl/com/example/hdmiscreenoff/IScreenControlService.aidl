package com.example.hdmiscreenoff;

interface IScreenControlService {
    void destroy() = 16777114;
    boolean setInternalDisplayPower(boolean turnOn) = 1;
    boolean setResolution16By9(boolean enable) = 2;
}
