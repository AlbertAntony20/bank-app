package com.example.bank.jpa.config;

import java.sql.Types;

import org.hibernate.dialect.MySQLDialect;

public class BankMySQLDialect extends MySQLDialect {

    @Override
    public boolean equivalentTypes(int typeCode1, int typeCode2) {

        if (super.equivalentTypes(typeCode1, typeCode2)) {
            return true;
        }

        boolean charAndVarchar =
                (typeCode1 == Types.CHAR && typeCode2 == Types.VARCHAR)
                || (typeCode1 == Types.VARCHAR && typeCode2 == Types.CHAR);

        return charAndVarchar;
    }
}