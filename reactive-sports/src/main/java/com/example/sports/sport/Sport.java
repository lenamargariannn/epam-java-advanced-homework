package com.example.sports.sport;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

/**
 * A sport. The id is assigned by the database.
 *
 * <p>Table and column names are given explicitly in lower case: Spring Data quotes identifiers, and the H2 dialect
 * used by the tests would otherwise quote derived column names in upper case.
 */
@Table("sport")
public record Sport(@Id @Column("id") Integer id, @Column("name") String name) {

    public static Sport named(String name) {
        return new Sport(null, name);
    }
}
