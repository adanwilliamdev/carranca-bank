-- Upgrade para Spring Boot 4 / Spring Security 7: as sessões gravadas pela versão anterior guardam objetos
-- serializados que a nova versão não consegue ler. Apagá-las só exige um novo login.
-- (SPRING_SESSION_ATTRIBUTES é apagada em cascata.)
DELETE FROM SPRING_SESSION;
