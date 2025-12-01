package org.example.web_server.model;

import io.ebean.Model;
import jakarta.persistence.*;
import lombok.*;

import java.util.List;

@Entity
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User extends Model {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;
    private String username;
    private String fname;
    private String lname;
    private String email;
    private String password;
    private String avatarPath;

    @OneToMany(mappedBy = "owner")
    private List<Blog> blogs;

    @OneToMany(mappedBy = "owner")
    private List<Comment> comments;

}
