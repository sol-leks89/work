package net.brakingpoint.telemetryWriter;

import java.io.*;
import java.net.*;
import java.sql.Timestamp;
import java.security.*;
import java.time.zone.*;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;


import net.brakingpoint.telemetryInterfaces.*;

public class TelemetryWriter {
  static BufferedWriter writer = null;
  static String filename =  "telemetry.txt"; 
  private static final Logger logger = LogManager.getLogger(TelemetryWriter.class);
  
  
  public static void WriteTelemetry(iTelemetry forzaBuf) throws IOException {
      
    if (forzaBuf.LogThisPacket())  {
      if (writer == null) {
        // is this a new race or a continuation?
        try {
          if (forzaBuf.IsNewFile() == true) {
            // new race 
            filename = forzaBuf.CreateFileName();
            writer = new BufferedWriter(new FileWriter(filename));   
            logger.info("Creating telemetry file: " + filename);
            writer.write(forzaBuf.BuildFirstLine());
                
          }
          else {// continuation 
            writer = new BufferedWriter(new FileWriter(filename, true));   
          }
        } catch (Exception e) {
          logger.error(e.getMessage());
        }     
      }  // if writer is null
      String line = forzaBuf.BuildDataLine();
      try {
        writer.write(line);
      } catch (Exception e) {
        logger.error(e.getMessage());
      }
    
    } // race is on 
    else { //the race is no longer on
      if (writer != null)
        writer.close();
      writer = null;
    }  
  } // end function
} // end class