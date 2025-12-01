package org.example.web_server.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.List;

@Entity
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Blog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne
    @JoinColumn(name = "owner_id")   // tên cột trong bảng Blog
    private User owner;

    private String title;
    private String content;

    @OneToMany(mappedBy = "blog")
    private List<Comment> comments;
}
