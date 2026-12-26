package com.runtimerangers.routing.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "category_skills")
@Getter
@Setter
public class CategorySkill {
    @Id
    private Long categoryId;

    private Long skillId;
}
