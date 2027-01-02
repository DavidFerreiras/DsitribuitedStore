/*
MIT License

Copyright (c) 2025, Nuno Datia, ISEL

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
*/
package sic.saga.demo.stock.entity;

import javax.persistence.*;

import org.hibernate.annotations.GenerationTime;
import org.hibernate.annotations.Generated;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "stores", schema = "retail")
public class Store {

    public Store(String code, String name, String address, String phone, String timezone) {
        super();
        this.code = code;
        this.name = name;
        this.address = address;
        this.phone = phone;
        this.timezone = timezone;
    }
    public Store(){ updatedAt=Instant.now();}

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "store_id")
    private Long id;

    @Override
    public String toString() {
        return "Store [id=" + id + ", code=" + code + ", name=" + name + ", address=" + address + ", phone=" + phone
                + ", timezone=" + timezone + ", createdAt=" + createdAt + ", updatedAt=" + updatedAt + "]";
    }

    @Column(name = "code", nullable = false, unique = true)
    private String code;

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    @Override public boolean equals(Object object) {
        if (!(object instanceof Store)) return false;
        Store store = (Store) object;
        return java.util.Objects.equals(id, store.id) && java.util.Objects.equals(createdAt, store.createdAt) && java.util.Objects.equals(updatedAt, store.updatedAt);
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getId() {
        return id;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public String getPhone() {
        return phone;
    }

    public String getTimezone() {
        return timezone;
    }
    public Instant getCreatedAt() {
        return createdAt;
    }
    public Instant getUpdatedAt() {
        return updatedAt;
    }

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "address")
    private String address;

    @Column(name = "phone")
    private String phone;

    @Column(name = "timezone", nullable = false)
    private String timezone = "Europe/Lisbon";

    @Column(name = "location_type", nullable = false)
    private String locationType = "STORE";

    @Column(name = "last_sync_at")
    private Instant lastSyncAt;

    public String getLocationType() {
        return locationType;
    }

    public void setLocationType(String locationType) {
        this.locationType = locationType;
    }

    public boolean isHeadquarters() {
        return "HQ".equals(locationType);
    }

    public Instant getLastSyncAt() {
        return lastSyncAt;
    }

    public void setLastSyncAt(Instant lastSyncAt) {
        this.lastSyncAt = lastSyncAt;
    }

    @Column(name = "created_at", nullable = true, updatable = false, columnDefinition = "timestamptz")
    @org.hibernate.annotations.Generated(org.hibernate.annotations.GenerationTime.INSERT)
    private Instant createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false, nullable = false)
    @Generated(GenerationTime.ALWAYS)
    private Instant updatedAt;
    
}