package com.wrakeeb.miccontrol;
interface IPrivacyShell {
    int status(int user);
    int setBlocked(int user, boolean blocked);
}