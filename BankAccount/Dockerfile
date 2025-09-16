FROM openjdk:17
EXPOSE 8200
ADD target/bank-accounts-1.0.0.jar /app/bank-accounts.jar
ENTRYPOINT [ "java", "-jar", "/app/bank-accounts.jar" ]