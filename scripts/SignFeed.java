import java.nio.file.*;
import java.security.*;
import java.security.cert.Certificate;
import java.util.Base64;
import java.io.File;
class SignFeed {
 public static void main(String[] args)throws Exception{
  if(args.length!=3)throw new IllegalArgumentException("Usage: java SignFeed.java keystore alias payload");
  char[] password=System.getenv("KEYSTORE_PASS").toCharArray();
  char[] keyPass=System.getenv("KEY_PASS")==null?password:System.getenv("KEY_PASS").toCharArray();
  KeyStore ks=KeyStore.getInstance(new File(args[0]),password);
  PrivateKey key=(PrivateKey)ks.getKey(args[1],keyPass);Certificate certificate=ks.getCertificate(args[1]);
  byte[] payload=Files.readAllBytes(Paths.get(args[2]));
  Signature s=Signature.getInstance("SHA256withRSA");s.initSign(key);s.update(payload);byte[] proof=s.sign();
  s.initVerify(certificate);s.update(payload);if(!s.verify(proof))throw new SecurityException("Signature self-test failed");
  System.out.println(Base64.getEncoder().encodeToString(proof));
 }
}
