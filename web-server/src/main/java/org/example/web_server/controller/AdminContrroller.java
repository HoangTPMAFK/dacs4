package org.example.web_server.controller;

import org.example.web_server.http.HttpRequest;
import org.example.web_server.http.HttpResponse;
import org.example.web_server.model.Admin;

import io.ebean.DB;

public class AdminContrroller {
    public void login(HttpRequest request, HttpResponse response) {
        String username = request.getBodyValue("username");
        String password = request.getBodyValue("password");

        Admin admin = DB.find(Admin.class)
                .where()
                .eq("username", username)
                .and()
                .eq("password", password)
                .findOne();
    }
}
